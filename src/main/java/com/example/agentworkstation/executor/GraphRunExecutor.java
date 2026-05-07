package com.example.agentworkstation.executor;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.example.agentworkstation.graph.CompiledTemplateGraph;
import com.example.agentworkstation.graph.GraphRuntimeAdapter;
import com.example.agentworkstation.graph.GraphStateFactory;
import com.example.agentworkstation.graph.GraphStateKeys;
import com.example.agentworkstation.graph.AgentWorkStationGraphCompiler;
import com.example.agentworkstation.recorder.AgentRun;
import com.example.agentworkstation.recorder.ExecutionRecorder;
import com.example.agentworkstation.recorder.RunStatus;
import com.example.agentworkstation.runtime.ExecutionBudget;
import com.example.agentworkstation.runtime.InvocationSnapshot;
import com.example.agentworkstation.template.FuncAgentTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Map;

@Service
public class GraphRunExecutor {

    private final RunRecoveryService runRecoveryService;
    private final AgentWorkStationGraphCompiler graphCompiler;
    private final GraphStateFactory graphStateFactory;
    private final GraphRuntimeAdapter graphRuntimeAdapter;
    private final ExecutionRecorder executionRecorder;
    private final ExecutionBudget executionBudget;

    public GraphRunExecutor(
            RunRecoveryService runRecoveryService,
            AgentWorkStationGraphCompiler graphCompiler,
            GraphStateFactory graphStateFactory,
            GraphRuntimeAdapter graphRuntimeAdapter,
            ExecutionRecorder executionRecorder,
            ExecutionBudget executionBudget
    ) {
        this.runRecoveryService = runRecoveryService;
        this.graphCompiler = graphCompiler;
        this.graphStateFactory = graphStateFactory;
        this.graphRuntimeAdapter = graphRuntimeAdapter;
        this.executionRecorder = executionRecorder;
        this.executionBudget = executionBudget;
    }

    public AgentRun execute(String runId) {
        AgentRun run = runRecoveryService.findRun(runId);
        try {
            // GraphRunExecutor 是同步、异步、子 Agent 共用的唯一执行内核。
            // 这里先从已提交的 run 恢复快照，再把模板编译成 Graph 后执行。
            InvocationSnapshot snapshot = runRecoveryService.recoverSnapshot(run);
            FuncAgentTemplate template = runRecoveryService.findTemplateForRun(run);
            executionBudget.assertStepCountAllowed(template);
            CompiledTemplateGraph graph = graphCompiler.compile(template);
            run = prepareRun(run, graph);

            // Graph State 是各节点之间传递上下文的唯一载体，避免各执行入口各自维护状态。
            Map<String, Object> initialState = graphStateFactory.createInitialState(snapshot);
            OverAllState finalState = graphRuntimeAdapter.invoke(graph, initialState);
            return completeFromState(run.getId(), finalState);
        } catch (RuntimeException exception) {
            // API 层不返回堆栈，run 记录中只保存适合学习和排查的错误摘要。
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
