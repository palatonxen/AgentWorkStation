package com.example.minilynxe.agent;

import com.example.minilynxe.orchestration.StepExecutionResult;
import com.example.minilynxe.orchestration.AgentOrchestrator;
import com.example.minilynxe.orchestration.ExecutionSignalService;
import com.example.minilynxe.recorder.AgentRun;
import com.example.minilynxe.recorder.ExecutionRecorder;
import com.example.minilynxe.recorder.RunDetailQueryService;
import com.example.minilynxe.recorder.RunRecordContext;
import com.example.minilynxe.recorder.RunStatus;
import com.example.minilynxe.recorder.StepRunRecord;
import com.example.minilynxe.recorder.dto.RunDetailResponse;
import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.runtime.RequestSource;
import com.example.minilynxe.template.FuncAgentStep;
import com.example.minilynxe.template.FuncAgentTemplate;
import com.example.minilynxe.template.FuncAgentTemplateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Disabled("Legacy FakeLlmClient tests retained only until Graph runtime migration removes MiniDynamicAgent.")
class MiniDynamicAgentTests {

    @Autowired
    private MiniAgentLoop miniAgentLoop;

    @Autowired
    private FakeLlmClient fakeLlmClient;

    @Autowired
    private ExecutionRecorder executionRecorder;

    @Autowired
    private RunDetailQueryService runDetailQueryService;

    @Autowired
    private FuncAgentTemplateRepository templateRepository;

    @Autowired
    private AgentOrchestrator agentOrchestrator;

    @Autowired
    private ExecutionSignalService executionSignalService;

    @BeforeEach
    void setUp() {
        fakeLlmClient.clear();
    }

    @Test
    void completesWhenLlmReturnsPlainText() {
        AgentFixture fixture = createFixture(1, List.of("builtin.observationTool"));
        fakeLlmClient.enqueue(LlmClientResponse.text("plain step result"));

        StepExecutionResult result = agent(1).run(fixture.context(), fixture.step(), fixture.stepRun());
        RunDetailResponse detail = runDetailQueryService.getRunDetail(fixture.run().getId());

        assertThat(result.success()).isTrue();
        assertThat(result.content()).isEqualTo("plain step result");
        assertThat(detail.steps().get(0).thinkActs()).hasSize(1);
        assertThat(detail.steps().get(0).thinkActs().get(0).modelOutput()).isEqualTo("plain step result");
    }

    @Test
    void executesAllowedToolAndFeedsObservationToNextRound() {
        AgentFixture fixture = createFixture(2, List.of("builtin.calculatorTool"));
        fakeLlmClient.enqueue(LlmClientResponse.toolCall(new ToolCallRequest(
                "builtin.calculatorTool",
                Map.of("expression", "1 + 2"),
                "Calculate simple expression"
        )));
        fakeLlmClient.enqueue(LlmClientResponse.text("calculator result is 3"));

        StepExecutionResult result = agent(2).run(fixture.context(), fixture.step(), fixture.stepRun());
        RunDetailResponse detail = runDetailQueryService.getRunDetail(fixture.run().getId());

        assertThat(result.success()).isTrue();
        assertThat(result.content()).isEqualTo("calculator result is 3");
        assertThat(detail.steps().get(0).thinkActs()).hasSize(2);
        assertThat(detail.steps().get(0).thinkActs().get(0).observation()).isEqualTo("3");
        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls()).hasSize(1);
        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls().get(0).toolKey())
                .isEqualTo("builtin.calculatorTool");
        assertThat(fakeLlmClient.lastModelInput()).contains("observation:", "3");
    }

    @Test
    void rejectsUnauthorizedToolCall() {
        AgentFixture fixture = createFixture(2, List.of("builtin.observationTool"));
        fakeLlmClient.enqueue(LlmClientResponse.toolCall(new ToolCallRequest(
                "builtin.calculatorTool",
                Map.of("expression", "1 + 2"),
                "Try unauthorized tool"
        )));

        StepExecutionResult result = agent(2).run(fixture.context(), fixture.step(), fixture.stepRun());
        RunDetailResponse detail = runDetailQueryService.getRunDetail(fixture.run().getId());

        assertThat(result.success()).isFalse();
        assertThat(result.errorMessage()).contains("Tool is not allowed in current step: builtin.calculatorTool");
        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls()).hasSize(1);
        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls().get(0).errorMessage())
                .contains("Tool is not allowed in current step: builtin.calculatorTool");
    }

    @Test
    void terminatesWhenTerminateToolIsCalled() {
        AgentFixture fixture = createFixture(2, List.of("builtin.terminateTool"));
        fakeLlmClient.enqueue(LlmClientResponse.toolCall(new ToolCallRequest(
                "builtin.terminateTool",
                Map.of("finalAnswer", "final answer from terminate"),
                "Finish workflow"
        )));

        StepExecutionResult result = agent(2).run(fixture.context(), fixture.step(), fixture.stepRun());
        RunDetailResponse detail = runDetailQueryService.getRunDetail(fixture.run().getId());

        assertThat(result.success()).isTrue();
        assertThat(result.terminated()).isTrue();
        assertThat(result.finalResult()).isEqualTo("final answer from terminate");
        assertThat(fixture.context().getFinished()).isTrue();
        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls().get(0).terminable()).isTrue();
    }

    @Test
    void rejectsTerminateToolWithoutFinalAnswer() {
        AgentFixture fixture = createFixture(2, List.of("builtin.terminateTool"));
        fakeLlmClient.enqueue(LlmClientResponse.toolCall(new ToolCallRequest(
                "builtin.terminateTool",
                Map.of("finalAnswer", " "),
                "Finish workflow without answer"
        )));

        StepExecutionResult result = agent(2).run(fixture.context(), fixture.step(), fixture.stepRun());
        RunDetailResponse detail = runDetailQueryService.getRunDetail(fixture.run().getId());

        assertThat(result.success()).isFalse();
        assertThat(result.errorMessage()).isEqualTo("finalAnswer is required for terminateTool");
        assertThat(fixture.context().getFinished()).isFalse();
        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls().get(0).terminable()).isTrue();
        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls().get(0).errorMessage())
                .isEqualTo("finalAnswer is required for terminateTool");
    }

    @Test
    void orchestratorStopsAfterTerminateToolAndClearsSignal() {
        FuncAgentTemplate template = createTwoStepTerminateTemplate();
        String runId = UUID.randomUUID().toString();
        MiniExecutionContext context = createContext(runId, "Run workflow until terminate");
        AgentRun run = executionRecorder.createPendingRun(
                new RunRecordContext(
                        context.getRootRunId(),
                        context.getParentRunId(),
                        context.getCurrentRunId(),
                        context.getRunDepth(),
                        context.getUserInput(),
                        "{\"topic\":\"terminate\"}",
                        context.getUserInput()
                ),
                template,
                null
        );

        fakeLlmClient.enqueue(LlmClientResponse.toolCall(new ToolCallRequest(
                "builtin.terminateTool",
                Map.of("finalAnswer", "workflow final answer"),
                "Finish workflow"
        )));

        AgentRun completed = agentOrchestrator.execute(context, template, run);
        RunDetailResponse detail = runDetailQueryService.getRunDetail(run.getId());

        assertThat(completed.getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(completed.getFinalResult()).isEqualTo("workflow final answer");
        assertThat(context.getFinished()).isTrue();
        assertThat(context.getFinalResult()).isEqualTo("workflow final answer");
        assertThat(detail.steps()).hasSize(1);
        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls().get(0).terminable()).isTrue();
        assertThat(executionSignalService.getFinalResult(runId)).isNull();
    }

    @Test
    void failsWhenAgentExceedsMaxSteps() {
        AgentFixture fixture = createFixture(1, List.of("builtin.observationTool"));
        fakeLlmClient.enqueue(LlmClientResponse.toolCall(new ToolCallRequest(
                "builtin.observationTool",
                Map.of("observation", "keep going"),
                "Observe once"
        )));

        StepExecutionResult result = agent(1).run(fixture.context(), fixture.step(), fixture.stepRun());
        RunDetailResponse detail = runDetailQueryService.getRunDetail(fixture.run().getId());

        assertThat(result.success()).isFalse();
        assertThat(result.errorMessage()).isEqualTo("Agent exceeded max steps");
        assertThat(detail.steps().get(0).thinkActs()).hasSize(1);
        assertThat(detail.steps().get(0).thinkActs().get(0).toolCalls()).hasSize(1);
    }

    private MiniDynamicAgent agent(int maxStepsPerAgent) {
        return new MiniDynamicAgent(miniAgentLoop, maxStepsPerAgent);
    }

    private AgentFixture createFixture(int maxStepsPerAgent, List<String> allowedToolKeys) {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Mini Agent Template " + UUID.randomUUID());
        template.setDescription("Template used by MiniDynamicAgent tests");
        template.setOutputSpec("Step output");
        template.setMaxStepsPerAgent(maxStepsPerAgent);

        FuncAgentStep step = new FuncAgentStep();
        step.setStepOrder(1);
        step.setAgentName("Mini Agent");
        step.setInstruction("Run a finite loop");
        step.setExpectedOutput("Visible step result");
        step.setAllowedToolKeys(allowedToolKeys);
        template.addStep(step);
        template = templateRepository.save(template);
        step = template.getSteps().get(0);

        String runId = UUID.randomUUID().toString();
        MiniExecutionContext context = new MiniExecutionContext();
        context.setRunId(runId);
        context.setRootRunId(runId);
        context.setCurrentRunId(runId);
        context.setRunDepth(0);
        context.setRequestSource(RequestSource.TEST);
        context.setConversationId("conversation-" + runId);
        context.setUserInput("Run mini agent");
        context.setInputParams(Map.of("topic", "agent"));

        AgentRun run = executionRecorder.createPendingRun(
                new RunRecordContext(
                        context.getRootRunId(),
                        context.getParentRunId(),
                        context.getCurrentRunId(),
                        context.getRunDepth(),
                        context.getUserInput(),
                        "{\"topic\":\"agent\"}",
                        context.getUserInput()
                ),
                template,
                null
        );
        StepRunRecord stepRun = executionRecorder.startStep(run, step, null);

        return new AgentFixture(context, run, step, stepRun);
    }

    private FuncAgentTemplate createTwoStepTerminateTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Terminate Workflow Template " + UUID.randomUUID());
        template.setDescription("Template used by terminate workflow tests");
        template.setOutputSpec("Final answer");
        template.setMaxStepsPerAgent(2);

        FuncAgentStep terminateStep = new FuncAgentStep();
        terminateStep.setStepOrder(1);
        terminateStep.setAgentName("Terminating Agent");
        terminateStep.setInstruction("Finish the workflow.");
        terminateStep.setExpectedOutput("Final answer");
        terminateStep.setAllowedToolKeys(List.of("builtin.terminateTool"));
        template.addStep(terminateStep);

        FuncAgentStep skippedStep = new FuncAgentStep();
        skippedStep.setStepOrder(2);
        skippedStep.setAgentName("Skipped Agent");
        skippedStep.setInstruction("This step should not run.");
        skippedStep.setExpectedOutput("Should be skipped");
        skippedStep.setAllowedToolKeys(List.of("builtin.observationTool"));
        template.addStep(skippedStep);

        return templateRepository.save(template);
    }

    private MiniExecutionContext createContext(String runId, String userInput) {
        MiniExecutionContext context = new MiniExecutionContext();
        context.setRunId(runId);
        context.setRootRunId(runId);
        context.setCurrentRunId(runId);
        context.setRunDepth(0);
        context.setRequestSource(RequestSource.TEST);
        context.setConversationId("conversation-" + runId);
        context.setUserInput(userInput);
        context.setInputParams(Map.of("topic", "terminate"));
        return context;
    }

    @TestConfiguration
    static class MiniDynamicAgentTestConfig {

        @Bean
        @Primary
        FakeLlmClient fakeLlmClient() {
            return new FakeLlmClient();
        }
    }

    static class FakeLlmClient implements LlmClientPort {

        private final Queue<LlmClientResponse> responses = new ArrayDeque<>();
        private String lastModelInput;

        void enqueue(LlmClientResponse response) {
            responses.add(response);
        }

        void clear() {
            responses.clear();
            lastModelInput = null;
        }

        String lastModelInput() {
            return lastModelInput;
        }

        @Override
        public LlmClientResponse call(List<MiniAgentMessage> messages) {
            lastModelInput = messages.stream()
                    .map(MiniAgentMessage::content)
                    .reduce((left, right) -> left + "\n" + right)
                    .orElse("");
            return responses.isEmpty() ? LlmClientResponse.text("default fake result") : responses.remove();
        }
    }

    private record AgentFixture(
            MiniExecutionContext context,
            AgentRun run,
            FuncAgentStep step,
            StepRunRecord stepRun
    ) {
    }
}
