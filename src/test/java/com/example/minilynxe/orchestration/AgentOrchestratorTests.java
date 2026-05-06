package com.example.minilynxe.orchestration;

import com.example.minilynxe.agent.MiniDynamicAgent;
import com.example.minilynxe.recorder.AgentRun;
import com.example.minilynxe.recorder.ExecutionRecorder;
import com.example.minilynxe.recorder.RunRecordContext;
import com.example.minilynxe.recorder.RunStatus;
import com.example.minilynxe.recorder.StepRunRecord;
import com.example.minilynxe.recorder.dto.RunDetailResponse;
import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.template.FuncAgentStep;
import com.example.minilynxe.template.FuncAgentTemplate;
import com.example.minilynxe.template.FuncAgentTemplateRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestPropertySource(properties = "spring.ai.dashscope.api-key=")
class AgentOrchestratorTests {

    @Autowired
    private AgentOrchestrator agentOrchestrator;

    @Autowired
    private ExecutionRecorder executionRecorder;

    @Autowired
    private RunDetailQueryServiceBridge runDetailQueryServiceBridge;

    @Autowired
    private FuncAgentTemplateRepository templateRepository;

    @Test
    void executesAllStepsSuccessfully() {
        FuncAgentTemplate template = createTemplate(List.of("First Agent", "Second Agent", "Third Agent"));
        MiniExecutionContext context = createContext("all success");
        AgentRun run = createRun(context, template);

        AgentRun completed = agentOrchestrator.execute(context, template, run);
        RunDetailResponse detail = runDetailQueryServiceBridge.getRunDetail(completed.getId());

        assertThat(completed.getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(completed.getFinalResult()).contains("fake result for step 1");
        assertThat(context.getPreviousStepResults()).containsEntry(1, "fake result for step 1");
        assertThat(context.getPreviousStepResults()).containsEntry(2, "fake result for step 2");
        assertThat(context.getPreviousStepResults()).containsEntry(3, "fake result for step 3");
        assertThat(detail.steps()).hasSize(3);
        assertThat(detail.steps()).allSatisfy(step -> assertThat(step.status()).isEqualTo(RunStatus.COMPLETED));
    }

    @Test
    void failsRunAndStopsWhenSecondStepFails() {
        FuncAgentTemplate template = createTemplate(List.of("First Agent", "Fail Agent", "Third Agent"));
        MiniExecutionContext context = createContext("fail on second step");
        AgentRun run = createRun(context, template);

        AgentRun failed = agentOrchestrator.execute(context, template, run);
        RunDetailResponse detail = runDetailQueryServiceBridge.getRunDetail(failed.getId());

        assertThat(failed.getStatus()).isEqualTo(RunStatus.FAILED);
        assertThat(failed.getErrorMessage()).isEqualTo("forced step failure");
        assertThat(context.getPreviousStepResults()).containsOnlyKeys(1);
        assertThat(detail.steps()).hasSize(2);
        assertThat(detail.steps().get(1).status()).isEqualTo(RunStatus.FAILED);
    }

    @Test
    void failsRunAndCurrentStepWhenAgentThrows() {
        FuncAgentTemplate template = createTemplate(List.of("First Agent", "Throw Agent", "Third Agent"));
        MiniExecutionContext context = createContext("throw on second step");
        AgentRun run = createRun(context, template);

        AgentRun failed = agentOrchestrator.execute(context, template, run);
        RunDetailResponse detail = runDetailQueryServiceBridge.getRunDetail(failed.getId());

        assertThat(failed.getStatus()).isEqualTo(RunStatus.FAILED);
        assertThat(failed.getErrorMessage()).isEqualTo("forced agent exception");
        assertThat(detail.steps()).hasSize(2);
        assertThat(detail.steps().get(1).status()).isEqualTo(RunStatus.FAILED);
        assertThat(detail.steps().get(1).errorMessage()).isEqualTo("forced agent exception");
    }

    @Test
    void finishesRunAndStopsWhenSecondStepTerminates() {
        FuncAgentTemplate template = createTemplate(List.of("First Agent", "Terminate Agent", "Third Agent"));
        MiniExecutionContext context = createContext("terminate on second step");
        AgentRun run = createRun(context, template);

        AgentRun completed = agentOrchestrator.execute(context, template, run);
        RunDetailResponse detail = runDetailQueryServiceBridge.getRunDetail(completed.getId());

        assertThat(completed.getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(completed.getFinalResult()).isEqualTo("terminated final answer");
        assertThat(context.getFinished()).isTrue();
        assertThat(context.getFinalResult()).isEqualTo("terminated final answer");
        assertThat(context.getPreviousStepResults()).containsOnlyKeys(1, 2);
        assertThat(detail.steps()).hasSize(2);
    }

    @Test
    void passesPreviousStepResultsToNextAgent() {
        FuncAgentTemplate template = createTemplate(List.of("First Agent", "Check Previous Agent"));
        MiniExecutionContext context = createContext("check previous");
        AgentRun run = createRun(context, template);

        AgentRun completed = agentOrchestrator.execute(context, template, run);

        assertThat(completed.getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(context.getPreviousStepResults()).containsEntry(2, "previous=fake result for step 1");
        assertThat(completed.getFinalResult()).contains("previous=fake result for step 1");
    }

    private AgentRun createRun(MiniExecutionContext context, FuncAgentTemplate template) {
        return executionRecorder.createPendingRun(
                new RunRecordContext(
                        context.getRootRunId(),
                        context.getParentRunId(),
                        context.getCurrentRunId(),
                        context.getRunDepth(),
                        context.getUserInput(),
                        null,
                        context.getUserInput()
                ),
                template,
                null
        );
    }

    private MiniExecutionContext createContext(String userInput) {
        String runId = UUID.randomUUID().toString();
        MiniExecutionContext context = new MiniExecutionContext();
        context.setRunId(runId);
        context.setRootRunId(runId);
        context.setCurrentRunId(runId);
        context.setRunDepth(0);
        context.setUserInput(userInput);
        return context;
    }

    private FuncAgentTemplate createTemplate(List<String> agentNames) {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Orchestrator Template " + UUID.randomUUID());
        template.setDescription("Template used by orchestrator tests");
        template.setOutputSpec("Mock output");
        template.setMaxStepsPerAgent(agentNames.size());

        for (int i = 0; i < agentNames.size(); i++) {
            FuncAgentStep step = new FuncAgentStep();
            step.setStepOrder(i + 1);
            step.setAgentName(agentNames.get(i));
            step.setInstruction("Run orchestrator step " + (i + 1));
            step.setAllowedToolKeys(List.of("builtin.observationTool"));
            template.addStep(step);
        }

        return templateRepository.save(template);
    }

    @TestConfiguration
    static class AgentOrchestratorTestConfig {

        @Bean
        @Primary
        MiniDynamicAgentFactory fakeMiniDynamicAgentFactory() {
            return new MiniDynamicAgentFactory(null) {
                @Override
                public MiniDynamicAgent createAgent(FuncAgentStep step) {
                    return new FakeMiniDynamicAgent();
                }
            };
        }

        @Bean
        RunDetailQueryServiceBridge runDetailQueryServiceBridge(
                com.example.minilynxe.recorder.RunDetailQueryService runDetailQueryService
        ) {
            return new RunDetailQueryServiceBridge(runDetailQueryService);
        }
    }

    private static class FakeMiniDynamicAgent extends MiniDynamicAgent {

        private FakeMiniDynamicAgent() {
            super(null, 1);
        }

        @Override
        public StepExecutionResult run(MiniExecutionContext context, FuncAgentStep step, StepRunRecord stepRun) {
            if (step.getAgentName().contains("Fail")) {
                return StepExecutionResult.failed("forced step failure");
            }
            if (step.getAgentName().contains("Throw")) {
                throw new RuntimeException("forced agent exception");
            }
            if (step.getAgentName().contains("Terminate")) {
                return StepExecutionResult.terminated("terminate content", "terminated final answer");
            }
            if (step.getAgentName().contains("Check Previous")) {
                return StepExecutionResult.success("previous=" + context.getPreviousStepResults().get(1));
            }
            return StepExecutionResult.success("fake result for step " + step.getStepOrder());
        }
    }

    record RunDetailQueryServiceBridge(com.example.minilynxe.recorder.RunDetailQueryService delegate) {

        RunDetailResponse getRunDetail(String runId) {
            return delegate.getRunDetail(runId);
        }
    }
}
