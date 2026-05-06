package com.example.minilynxe.executor;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.example.minilynxe.graph.CompiledTemplateGraph;
import com.example.minilynxe.graph.GraphRuntimeAdapter;
import com.example.minilynxe.graph.GraphStateFactory;
import com.example.minilynxe.graph.GraphStateKeys;
import com.example.minilynxe.graph.MiniLynxeGraphCompiler;
import com.example.minilynxe.recorder.AgentRun;
import com.example.minilynxe.recorder.ExecutionRecorder;
import com.example.minilynxe.recorder.RunStatus;
import com.example.minilynxe.runtime.InvocationSnapshot;
import com.example.minilynxe.template.FuncAgentTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Map;

@Service
public class GraphRunExecutor {

    private final RunRecoveryService runRecoveryService;
    private final MiniLynxeGraphCompiler graphCompiler;
    private final GraphStateFactory graphStateFactory;
    private final GraphRuntimeAdapter graphRuntimeAdapter;
    private final ExecutionRecorder executionRecorder;

    public GraphRunExecutor(
            RunRecoveryService runRecoveryService,
            MiniLynxeGraphCompiler graphCompiler,
            GraphStateFactory graphStateFactory,
            GraphRuntimeAdapter graphRuntimeAdapter,
            ExecutionRecorder executionRecorder
    ) {
        this.runRecoveryService = runRecoveryService;
        this.graphCompiler = graphCompiler;
        this.graphStateFactory = graphStateFactory;
        this.graphRuntimeAdapter = graphRuntimeAdapter;
        this.executionRecorder = executionRecorder;
    }

    public AgentRun execute(String runId) {
        AgentRun run = runRecoveryService.findRun(runId);
        try {
            InvocationSnapshot snapshot = runRecoveryService.recoverSnapshot(run);
            FuncAgentTemplate template = runRecoveryService.findTemplateForRun(run);
            CompiledTemplateGraph graph = graphCompiler.compile(template);
            run = prepareRun(run, graph);

            Map<String, Object> initialState = graphStateFactory.createInitialState(snapshot);
            OverAllState finalState = graphRuntimeAdapter.invoke(graph, initialState);
            return completeFromState(run.getId(), finalState);
        } catch (RuntimeException exception) {
            return failRun(run.getId(), messageOf(exception));
        }
    }

    public AgentRun failRun(String runId, String errorMessage) {
        AgentRun run = runRecoveryService.findRun(runId);
        if (run.getStatus() == RunStatus.COMPLETED || run.getStatus() == RunStatus.FAILED) {
            return run;
        }
        return executionRecorder.failRun(run, StringUtils.hasText(errorMessage) ? errorMessage : "Graph execution failed");
    }

    private AgentRun prepareRun(AgentRun run, CompiledTemplateGraph graph) {
        run.setGraphId(graph.definition().graphId());
        run.setGraphVersion(graph.definition().graphVersion());
        run.setModelProvider("dashscope");
        run = runRecoveryService.saveRun(run);
        if (run.getStatus() == RunStatus.PENDING) {
            return executionRecorder.markRunRunning(run);
        }
        return run;
    }

    private AgentRun completeFromState(String runId, OverAllState finalState) {
        AgentRun run = runRecoveryService.findRun(runId);
        String error = valueAsString(finalState, GraphStateKeys.ERROR);
        if (StringUtils.hasText(error)) {
            return executionRecorder.failRun(run, error);
        }
        boolean finished = finalState.value(GraphStateKeys.FINISHED, false);
        String finalResult = valueAsString(finalState, GraphStateKeys.FINAL_RESULT);
        if (!finished) {
            return executionRecorder.failRun(run, "Graph execution finished without completed state");
        }
        return executionRecorder.finishRun(run, StringUtils.hasText(finalResult) ? finalResult : "template graph completed");
    }

    private String valueAsString(OverAllState state, String key) {
        return state.value(key)
                .map(String::valueOf)
                .orElse(null);
    }

    private String messageOf(RuntimeException exception) {
        return exception.getMessage() == null ? exception.getClass().getName() : exception.getMessage();
    }
}
