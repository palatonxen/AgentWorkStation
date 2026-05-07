package com.example.agentworkstation.recorder;

import com.example.agentworkstation.publish.PublishedFuncAgent;
import com.example.agentworkstation.publish.PublishedFuncAgentService;
import com.example.agentworkstation.publish.dto.PublishAgentRequest;
import com.example.agentworkstation.recorder.dto.RunDetailResponse;
import com.example.agentworkstation.runtime.InvocationSnapshot;
import com.example.agentworkstation.runtime.RequestSource;
import com.example.agentworkstation.template.FuncAgentStep;
import com.example.agentworkstation.template.FuncAgentTemplate;
import com.example.agentworkstation.template.FuncAgentTemplateRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({
        ExecutionRecorder.class,
        RunDetailQueryService.class,
        PublishedFuncAgentService.class,
        ExecutionRecorderTests.JsonConfig.class
})
class ExecutionRecorderTests {

    @Autowired
    private ExecutionRecorder executionRecorder;

    @Autowired
    private RunDetailQueryService runDetailQueryService;

    @Autowired
    private FuncAgentTemplateRepository templateRepository;

    @Autowired
    private PublishedFuncAgentService publishedFuncAgentService;

    @Test
    void recordsRunTreeAndQueriesDetail() {
        FuncAgentTemplate template = createTemplate();
        PublishedFuncAgent published = createPublishedAgent(template);
        RunRecordContext context = RunRecordContext.root("Summarize this article", "{\"input\":\"article\"}");

        AgentRun run = executionRecorder.createPendingRun(context, template, published);
        assertThat(run.getStatus()).isEqualTo(RunStatus.PENDING);
        assertThat(run.getRootRunId()).isEqualTo(run.getId());

        run = executionRecorder.markRunRunning(run);
        StepRunRecord stepRun = executionRecorder.startStep(run, template.getSteps().get(0), context);
        ThinkActRecord thinkAct = executionRecorder.startThinkAct(context, stepRun, 1, "visible model input");

        thinkAct = executionRecorder.finishThinkActModelOutput(thinkAct, "visible model output");
        thinkAct = executionRecorder.updateThinkActAction(thinkAct, "TOOL_CALL", "Call observation tool");
        thinkAct = executionRecorder.updateThinkActObservation(thinkAct, "Observation from tool");

        ToolCallRecord toolCall = executionRecorder.recordToolCall(
                run,
                stepRun,
                thinkAct,
                "builtin.observationTool",
                "builtin",
                "observationTool",
                "{\"observation\":\"ok\"}",
                "{\"result\":\"ok\"}",
                false
        );

        thinkAct = executionRecorder.finishThinkAct(thinkAct);
        stepRun = executionRecorder.finishStep(stepRun, "step result");
        run = executionRecorder.finishRun(run, "final result");

        RunDetailResponse detail = runDetailQueryService.getRunDetail(run.getId());

        assertThat(detail.id()).isEqualTo(run.getId());
        assertThat(detail.status()).isEqualTo(RunStatus.COMPLETED);
        assertThat(detail.finalResult()).isEqualTo("final result");
        assertThat(detail.steps()).hasSize(1);

        assertThat(detail.steps().get(0).id()).isEqualTo(stepRun.getId());
        assertThat(detail.steps().get(0).status()).isEqualTo(RunStatus.COMPLETED);
        assertThat(detail.steps().get(0).thinkActs()).hasSize(1);

        assertThat(detail.steps().get(0).thinkActs().get(0).id()).isEqualTo(thinkAct.getId());
        assertThat(detail.steps().get(0).thinkActs().get(0).modelOutput()).isEqualTo("visible model output");
        assertThat(detail.steps().get(0).thinkActs().get(0).actionSummary()).isEqualTo("Call observation tool");
        assertThat(detail.steps().get(0).thinkActs().get(0).observation()).isEqualTo("Observation from tool");
        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls()).hasSize(1);

        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls().get(0).id()).isEqualTo(toolCall.getId());
        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls().get(0).toolKey())
                .isEqualTo("builtin.observationTool");
    }

    @Test
    void recordsFailures() {
        FuncAgentTemplate template = createTemplate();
        PublishedFuncAgent published = createPublishedAgent(template);

        AgentRun run = executionRecorder.createPendingRun(
                RunRecordContext.root("bad input", "{\"input\":\"bad\"}"),
                template,
                published
        );
        StepRunRecord stepRun = executionRecorder.startStep(run, template.getSteps().get(0), null);
        ThinkActRecord thinkAct = executionRecorder.startThinkAct(null, stepRun, 1, "model input");

        ToolCallRecord failedToolCall = executionRecorder.failToolCall(
                run,
                stepRun,
                thinkAct,
                "builtin.calculatorTool",
                "builtin",
                "calculatorTool",
                "{\"expression\":\"1/0\"}",
                "Division by zero",
                false
        );
        executionRecorder.failStep(stepRun, "step failed");
        run = executionRecorder.failRun(run, "run failed");

        RunDetailResponse detail = runDetailQueryService.getRunDetail(run.getId());

        assertThat(detail.status()).isEqualTo(RunStatus.FAILED);
        assertThat(detail.errorMessage()).isEqualTo("run failed");
        assertThat(detail.steps().get(0).errorMessage()).isEqualTo("step failed");
        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls().get(0).id()).isEqualTo(failedToolCall.getId());
        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls().get(0).errorMessage())
                .isEqualTo("Division by zero");
    }

    @Test
    void recordsGraphRuntimeSnapshotEventsModelTurnsAndToolCalls() {
        FuncAgentTemplate template = createTemplate();
        PublishedFuncAgent published = createPublishedAgent(template);
        String runId = UUID.randomUUID().toString();
        InvocationSnapshot snapshot = new InvocationSnapshot(
                runId,
                runId,
                null,
                runId,
                0,
                RequestSource.UI,
                "conversation-1",
                "upload-1",
                "calculate",
                Map.of("expression", "12 + 8"),
                template.getId(),
                template.getName(),
                published.getId(),
                published.getServiceGroup(),
                published.getToolName(),
                "tool-call-1"
        );

        AgentRun run = executionRecorder.createPendingRun(snapshot, template, published);
        StepRunRecord stepRun = executionRecorder.startStep(run, template.getSteps().get(0), null);
        GraphEventRecord graphEvent = executionRecorder.startGraphEvent(
                run.getId(),
                "graph-1",
                "step-1",
                "NODE_START",
                "{\"before\":true}"
        );
        executionRecorder.finishGraphEvent(graphEvent, "{\"delta\":true}", "{\"after\":true}", "checkpoint-1");

        ModelTurnRecord modelTurn = executionRecorder.startModelTurn(
                run,
                stepRun,
                "step-1",
                1,
                "qwen-plus",
                "[{\"role\":\"user\"}]"
        );
        executionRecorder.finishModelTurn(
                modelTurn,
                "{\"role\":\"assistant\"}",
                true,
                "tool_calls",
                "{\"totalTokens\":10}"
        );

        ToolCallRecord toolCall = executionRecorder.startToolCall(
                run.getId(),
                stepRun.getId(),
                null,
                "builtin.calculatorTool",
                "calculatorTool",
                "builtin",
                "calculatorTool",
                "{\"expression\":\"12 + 8\"}",
                "{\"conversationId\":\"conversation-1\"}",
                false
        );
        executionRecorder.finishToolCall(toolCall, "{\"result\":\"20\"}");
        executionRecorder.incrementModelCallCount(run);
        run = executionRecorder.incrementToolCallCount(run);

        RunDetailResponse detail = runDetailQueryService.getRunDetail(run.getId());

        assertThat(run.getInvocationSnapshotJson()).contains("conversation-1", "upload-1", "tool-call-1");
        assertThat(detail.requestSource()).isEqualTo("UI");
        assertThat(detail.conversationId()).isEqualTo("conversation-1");
        assertThat(detail.uploadKey()).isEqualTo("upload-1");
        assertThat(detail.invocationSnapshotJson()).contains("\"expression\":\"12 + 8\"");
        assertThat(detail.totalModelCalls()).isEqualTo(1);
        assertThat(detail.totalToolCalls()).isEqualTo(1);
        assertThat(detail.graphEvents()).hasSize(1);
        assertThat(detail.graphEvents().get(0).checkpointId()).isEqualTo("checkpoint-1");
        assertThat(detail.modelTurns()).hasSize(1);
        assertThat(detail.modelTurns().get(0).hasToolCalls()).isTrue();
        assertThat(detail.toolCalls()).hasSize(1);
        assertThat(detail.toolCalls().get(0).modelToolName()).isEqualTo("calculatorTool");
        assertThat(detail.toolCalls().get(0).toolContextJson()).contains("conversation-1");
        assertThat(detail.toolCalls().get(0).status()).isEqualTo(RunStatus.COMPLETED);
    }

    private FuncAgentTemplate createTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Recorder Template " + UUID.randomUUID());
        template.setDescription("Template used by recorder tests");
        template.setOutputSpec("Markdown");
        template.setMaxStepsPerAgent(3);

        FuncAgentStep step = new FuncAgentStep();
        step.setStepOrder(1);
        step.setAgentName("Recorder Agent");
        step.setInstruction("Record this step");
        step.setModelName("qwen-plus");
        step.setExpectedOutput("Recorded output");
        step.setAllowedToolKeys(List.of("builtin.observationTool"));
        template.addStep(step);

        return templateRepository.save(template);
    }

    private PublishedFuncAgent createPublishedAgent(FuncAgentTemplate template) {
        String serviceGroup = "recorder" + UUID.randomUUID().toString().replace("-", "");
        publishedFuncAgentService.publish(new PublishAgentRequest(
                template.getId(),
                "recordTool",
                serviceGroup,
                "Recorder test tool",
                "{\"type\":\"object\"}",
                true
        ));
        return publishedFuncAgentService.findEnabledByServiceGroupAndToolName(serviceGroup, "recordTool");
    }

    @TestConfiguration
    static class JsonConfig {

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }
    }
}
