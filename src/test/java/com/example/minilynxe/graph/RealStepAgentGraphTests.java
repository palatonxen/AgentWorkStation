package com.example.minilynxe.graph;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.example.minilynxe.recorder.AgentRun;
import com.example.minilynxe.recorder.ExecutionRecorder;
import com.example.minilynxe.recorder.ModelTurnRecordRepository;
import com.example.minilynxe.recorder.RunStatus;
import com.example.minilynxe.recorder.StepRunRecordRepository;
import com.example.minilynxe.recorder.ToolCallRecordRepository;
import com.example.minilynxe.runtime.InvocationSnapshot;
import com.example.minilynxe.runtime.RequestSource;
import com.example.minilynxe.template.FuncAgentStep;
import com.example.minilynxe.template.FuncAgentTemplate;
import com.example.minilynxe.template.FuncAgentTemplateRepository;
import com.example.minilynxe.tool.CalculatorTools;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RealStepAgentGraphTests {

    @Autowired
    private MiniLynxeGraphCompiler graphCompiler;

    @Autowired
    private GraphRuntimeAdapter graphRuntimeAdapter;

    @Autowired
    private GraphStateFactory graphStateFactory;

    @Autowired
    private ExecutionRecorder executionRecorder;

    @Autowired
    private FuncAgentTemplateRepository templateRepository;

    @Autowired
    private ToolCallRecordRepository toolCallRecordRepository;

    @Autowired
    private StepRunRecordRepository stepRunRecordRepository;

    @Autowired
    private ModelTurnRecordRepository modelTurnRecordRepository;

    @Test
    void oneNodeCalculatorGraphCallsRealModelAndTool() {
        FuncAgentTemplate template = templateRepository.save(calculatorTemplate());
        String runId = UUID.randomUUID().toString();
        InvocationSnapshot snapshot = new InvocationSnapshot(
                runId,
                runId,
                null,
                runId,
                0,
                RequestSource.TEST,
                "conversation-step-agent",
                "upload-step-agent",
                "Use calculatorTool to calculate this exact expression before answering: (12 + 8) * 3 / 5",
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
        template.setName("Real Step Agent Calculator " + UUID.randomUUID());
        template.setDescription("One-node graph that must call calculatorTool");
        template.setOutputSpec("Final numeric answer");
        template.setMaxStepsPerAgent(1);

        FuncAgentStep step = new FuncAgentStep();
        step.setStepOrder(1);
        step.setAgentName("calculator-step-agent");
        step.setInstruction("""
                You must use calculatorTool for arithmetic.
                Calculate the expression (12 + 8) * 3 / 5 using calculatorTool before answering.
                Answer with the final numeric result after the tool returns.
                """);
        step.setExpectedOutput("The final numeric result.");
        step.setModelName("qwen-plus");
        step.setAllowedToolKeys(List.of(CalculatorTools.TOOL_KEY));
        template.addStep(step);
        return template;
    }
}
