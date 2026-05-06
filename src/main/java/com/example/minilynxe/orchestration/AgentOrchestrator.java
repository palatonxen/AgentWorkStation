package com.example.minilynxe.orchestration;

import com.example.minilynxe.agent.MiniDynamicAgent;
import com.example.minilynxe.recorder.AgentRun;
import com.example.minilynxe.recorder.ExecutionRecorder;
import com.example.minilynxe.recorder.RunRecordContext;
import com.example.minilynxe.recorder.StepRunRecord;
import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.template.FuncAgentStep;
import com.example.minilynxe.template.FuncAgentTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Comparator;
import java.util.List;

@Service
@Deprecated(forRemoval = false)
public class AgentOrchestrator {

    private final ExecutionRecorder executionRecorder;
    private final MiniDynamicAgentFactory agentFactory;
    private final ExecutionSignalService signalService;

    public AgentOrchestrator(
            ExecutionRecorder executionRecorder,
            MiniDynamicAgentFactory agentFactory,
            ExecutionSignalService signalService
    ) {
        this.executionRecorder = executionRecorder;
        this.agentFactory = agentFactory;
        this.signalService = signalService;
    }

    @Transactional
    public AgentRun execute(MiniExecutionContext context, FuncAgentTemplate template, AgentRun run) {
        try {
            AgentRun running = executionRecorder.markRunRunning(run);

            List<FuncAgentStep> steps = template.getSteps().stream()
                    .sorted(Comparator.comparing(FuncAgentStep::getStepOrder))
                    .toList();

            for (FuncAgentStep step : steps) {
                StepRunRecord stepRun = executionRecorder.startStep(running, step, toRecordContext(context));
                StepExecutionResult result;
                try {
                    result = agentFactory.createAgent(step).run(context, step, stepRun);
                } catch (Exception exception) {
                    String errorMessage = StringUtils.hasText(exception.getMessage())
                            ? exception.getMessage()
                            : "Step execution failed";
                    executionRecorder.failStep(stepRun, errorMessage);
                    return executionRecorder.failRun(running, errorMessage);
                }

                if (!result.success()) {
                    String errorMessage = StringUtils.hasText(result.errorMessage())
                            ? result.errorMessage()
                            : "Step execution failed";
                    executionRecorder.failStep(stepRun, errorMessage);
                    return executionRecorder.failRun(running, errorMessage);
                }

                String stepResult = result.content();
                executionRecorder.finishStep(stepRun, stepResult);
                context.getPreviousStepResults().put(step.getStepOrder(), stepResult);

                if (result.terminated() || Boolean.TRUE.equals(context.getFinished())) {
                    String finalResult = firstText(
                            result.finalResult(),
                            context.getFinalResult(),
                            signalService.getFinalResult(running.getId()),
                            stepResult
                    );
                    context.setFinished(true);
                    context.setFinalResult(finalResult);
                    return executionRecorder.finishRun(running, finalResult);
                }
            }

            String signaledFinalResult = signalService.getFinalResult(running.getId());
            if (StringUtils.hasText(signaledFinalResult)) {
                context.setFinished(true);
                context.setFinalResult(signaledFinalResult);
                return executionRecorder.finishRun(running, signaledFinalResult);
            }

            String finalResult = fallbackFinalResult(context);
            context.setFinished(true);
            context.setFinalResult(finalResult);
            return executionRecorder.finishRun(running, finalResult);
        } catch (Exception exception) {
            String errorMessage = StringUtils.hasText(exception.getMessage())
                    ? exception.getMessage()
                    : "Execution failed";
            return executionRecorder.failRun(run, errorMessage);
        } finally {
            signalService.clear(run.getId());
        }
    }

    private RunRecordContext toRecordContext(MiniExecutionContext context) {
        return new RunRecordContext(
                context.getRootRunId(),
                context.getParentRunId(),
                context.getCurrentRunId(),
                context.getRunDepth(),
                context.getUserInput(),
                null,
                currentAgentInput(context)
        );
    }

    private String currentAgentInput(MiniExecutionContext context) {
        if (context.getPreviousStepResults().isEmpty()) {
            return context.getUserInput();
        }
        return fallbackFinalResult(context);
    }

    private String fallbackFinalResult(MiniExecutionContext context) {
        return String.join(System.lineSeparator(), context.getPreviousStepResults().values());
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return null;
    }
}
