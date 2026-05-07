package com.example.agentworkstation.integration;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.example.agentworkstation.graph.CompiledTemplateGraph;
import com.example.agentworkstation.graph.GraphRuntimeAdapter;
import com.example.agentworkstation.graph.GraphStateFactory;
import com.example.agentworkstation.graph.GraphStateKeys;
import com.example.agentworkstation.graph.AgentWorkStationGraphCompiler;
import com.example.agentworkstation.recorder.AgentRun;
import com.example.agentworkstation.recorder.ExecutionRecorder;
import com.example.agentworkstation.recorder.ModelTurnRecordRepository;
import com.example.agentworkstation.recorder.RunStatus;
import com.example.agentworkstation.recorder.StepRunRecordRepository;
import com.example.agentworkstation.recorder.ToolCallRecordRepository;
import com.example.agentworkstation.runtime.InvocationSnapshot;
import com.example.agentworkstation.runtime.RequestSource;
import com.example.agentworkstation.template.FuncAgentTemplate;
import com.example.agentworkstation.template.ToolChoicePolicy;
import com.example.agentworkstation.tool.CalculatorTools;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RealGraphWorkflowIT extends RealAgentIntegrationTestBase {

    @Autowired
    private AgentWorkStationGraphCompiler graphCompiler;

    @Autowired
    private GraphRuntimeAdapter graphRuntimeAdapter;

    @Autowired
    private GraphStateFactory graphStateFactory;

    @Autowired
    private ExecutionRecorder executionRecorder;

    @Autowired
    private ToolCallRecordRepository toolCallRecordRepository;

    @Autowired
    private StepRunRecordRepository stepRunRecordRepository;

    @Autowired
    private ModelTurnRecordRepository modelTurnRecordRepository;

    @Test
    void compilesGraphAndExecutesRealCalculatorStep() {
        FuncAgentTemplate template = templateRepository.save(calculatorTemplate());
        String runId = UUID.randomUUID().toString();
        InvocationSnapshot snapshot = new InvocationSnapshot(
                runId,
                runId,
                null,
                runId,
                0,
                RequestSource.TEST,
                "conversation-graph-it",
                "upload-graph-it",
                "Use calculatorTool to calculate exactly (12 + 8) * 3 / 5 before answering.",
                Map.of("expression", "(12 + 8) * 3 / 5"),
                template.getId(),
                template.getName(),
                null,
                null,
                null,
                null
        );
        AgentRun run = executionRecorder.createPendingRun(snapshot, template, null);

        CompiledTemplateGraph graph = graphCompiler.compile(template);
        OverAllState finalState = graphRuntimeAdapter.invoke(graph, graphStateFactory.createInitialState(snapshot));

        assertThat(finalState.value(GraphStateKeys.FINAL_RESULT, "")).isNotBlank();
        assertThat(stepRunRecordRepository.findByRunIdOrderByStepOrderAscStartedAtAsc(run.getId()))
                .hasSize(1)
                .allSatisfy(stepRun -> assertThat(stepRun.getStatus()).isEqualTo(RunStatus.COMPLETED));
        assertThat(modelTurnRecordRepository.findByRunIdOrderByRoundIndexAscStartedAtAsc(run.getId()))
                .isNotEmpty();
        assertThat(toolCallRecordRepository.findByRunIdOrderByCalledAtAsc(run.getId()))
                .anySatisfy(toolCall -> {
                    assertThat(toolCall.getToolKey()).isEqualTo(CalculatorTools.TOOL_KEY);
                    assertThat(toolCall.getStatus()).isEqualTo(RunStatus.COMPLETED);
                });
    }

    private FuncAgentTemplate calculatorTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Real Graph Workflow " + UUID.randomUUID());
        template.setDescription("Graph workflow that must call calculatorTool");
        template.setOutputSpec("Final numeric answer");
        template.setMaxStepsPerAgent(1);
        template.addStep(step(
                1,
                "Graph Calculator Agent",
                """
                        You must call calculatorTool for arithmetic.
                        Calculate exactly (12 + 8) * 3 / 5 using calculatorTool before answering.
                        Use native tool calling.
                        """,
                List.of(CalculatorTools.TOOL_KEY),
                List.of(CalculatorTools.TOOL_KEY),
                ToolChoicePolicy.REQUIRED_ALL
        ));
        return template;
    }
}
