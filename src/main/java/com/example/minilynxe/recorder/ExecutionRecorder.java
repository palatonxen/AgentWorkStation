package com.example.minilynxe.recorder;

import com.example.minilynxe.publish.PublishedFuncAgent;
import com.example.minilynxe.template.FuncAgentStep;
import com.example.minilynxe.template.FuncAgentTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class ExecutionRecorder {

    private final AgentRunRepository agentRunRepository;
    private final StepRunRecordRepository stepRunRecordRepository;
    private final ThinkActRecordRepository thinkActRecordRepository;
    private final ToolCallRecordRepository toolCallRecordRepository;

    public ExecutionRecorder(
            AgentRunRepository agentRunRepository,
            StepRunRecordRepository stepRunRecordRepository,
            ThinkActRecordRepository thinkActRecordRepository,
            ToolCallRecordRepository toolCallRecordRepository
    ) {
        this.agentRunRepository = agentRunRepository;
        this.stepRunRecordRepository = stepRunRecordRepository;
        this.thinkActRecordRepository = thinkActRecordRepository;
        this.toolCallRecordRepository = toolCallRecordRepository;
    }

    @Transactional
    public AgentRun createPendingRun(
            RunRecordContext context,
            FuncAgentTemplate template,
            PublishedFuncAgent published
    ) {
        AgentRun run = new AgentRun();
        if (context != null && context.currentRunId() != null) {
            run.setId(context.currentRunId());
        }
        run.setStatus(RunStatus.PENDING);
        run.setRootRunId(context == null ? null : context.rootRunId());
        run.setParentRunId(context == null ? null : context.parentRunId());
        run.setCurrentRunId(context == null ? null : context.currentRunId());
        run.setRunDepth(context == null || context.runDepth() == null ? 0 : context.runDepth());
        run.setUserInput(context == null ? null : context.userInput());
        run.setInputParamsJson(context == null ? null : context.inputParamsJson());
        run.setTemplateId(template.getId());
        run.setTemplateName(template.getName());
        if (published != null) {
            run.setPublishedAgentId(published.getId());
            run.setServiceGroup(published.getServiceGroup());
            run.setToolName(published.getToolName());
        }
        return agentRunRepository.save(run);
    }

    @Transactional
    public AgentRun markRunRunning(AgentRun run) {
        run.setStatus(RunStatus.RUNNING);
        return agentRunRepository.save(run);
    }

    @Transactional
    public AgentRun finishRun(AgentRun run, String finalResult) {
        run.setStatus(RunStatus.COMPLETED);
        run.setFinalResult(finalResult);
        run.setFinishedAt(LocalDateTime.now());
        return agentRunRepository.save(run);
    }

    @Transactional
    public AgentRun failRun(AgentRun run, String errorMessage) {
        run.setStatus(RunStatus.FAILED);
        run.setErrorMessage(errorMessage);
        run.setFinishedAt(LocalDateTime.now());
        return agentRunRepository.save(run);
    }

    @Transactional
    public StepRunRecord startStep(AgentRun run, FuncAgentStep step, RunRecordContext context) {
        StepRunRecord stepRun = new StepRunRecord();
        stepRun.setRunId(run.getId());
        stepRun.setStepOrder(step.getStepOrder());
        stepRun.setAgentName(step.getAgentName());
        stepRun.setInstruction(step.getInstruction());
        stepRun.setModelName(step.getModelName());
        stepRun.setAgentInput(context == null ? null : context.agentInput());
        stepRun.setStatus(RunStatus.RUNNING);
        return stepRunRecordRepository.save(stepRun);
    }

    @Transactional
    public StepRunRecord finishStep(StepRunRecord stepRun, String result) {
        stepRun.setStatus(RunStatus.COMPLETED);
        stepRun.setStepResult(result);
        stepRun.setFinishedAt(LocalDateTime.now());
        return stepRunRecordRepository.save(stepRun);
    }

    @Transactional
    public StepRunRecord failStep(StepRunRecord stepRun, String errorMessage) {
        stepRun.setStatus(RunStatus.FAILED);
        stepRun.setErrorMessage(errorMessage);
        stepRun.setFinishedAt(LocalDateTime.now());
        return stepRunRecordRepository.save(stepRun);
    }

    @Transactional
    public ThinkActRecord startThinkAct(
            RunRecordContext context,
            StepRunRecord stepRun,
            Integer roundIndex,
            String modelInput
    ) {
        ThinkActRecord thinkAct = new ThinkActRecord();
        thinkAct.setRunId(stepRun.getRunId());
        thinkAct.setStepRunId(stepRun.getId());
        thinkAct.setRoundIndex(roundIndex);
        thinkAct.setModelInput(modelInput);
        thinkAct.setStatus(RunStatus.RUNNING);
        return thinkActRecordRepository.save(thinkAct);
    }

    @Transactional
    public ThinkActRecord finishThinkActModelOutput(ThinkActRecord thinkAct, String modelOutput) {
        thinkAct.setModelOutput(modelOutput);
        return thinkActRecordRepository.save(thinkAct);
    }

    @Transactional
    public ThinkActRecord updateThinkActAction(ThinkActRecord thinkAct, String actionType, String actionSummary) {
        thinkAct.setActionType(actionType);
        thinkAct.setActionSummary(actionSummary);
        return thinkActRecordRepository.save(thinkAct);
    }

    @Transactional
    public ThinkActRecord updateThinkActObservation(ThinkActRecord thinkAct, String observation) {
        thinkAct.setObservation(observation);
        return thinkActRecordRepository.save(thinkAct);
    }

    @Transactional
    public ThinkActRecord finishThinkAct(ThinkActRecord thinkAct) {
        thinkAct.setStatus(RunStatus.COMPLETED);
        thinkAct.setFinishedAt(LocalDateTime.now());
        return thinkActRecordRepository.save(thinkAct);
    }

    @Transactional
    public ToolCallRecord recordToolCall(
            AgentRun run,
            StepRunRecord stepRun,
            ThinkActRecord thinkAct,
            String toolKey,
            String serviceGroup,
            String toolName,
            String argumentsJson,
            String resultJson,
            Boolean terminable
    ) {
        ToolCallRecord toolCall = baseToolCall(run, stepRun, thinkAct, toolKey, serviceGroup, toolName, terminable);
        toolCall.setArgumentsJson(argumentsJson);
        toolCall.setResultJson(resultJson);
        toolCall.setFinishedAt(LocalDateTime.now());
        return toolCallRecordRepository.save(toolCall);
    }

    @Transactional
    public ToolCallRecord failToolCall(
            AgentRun run,
            StepRunRecord stepRun,
            ThinkActRecord thinkAct,
            String toolKey,
            String serviceGroup,
            String toolName,
            String argumentsJson,
            String errorMessage,
            Boolean terminable
    ) {
        ToolCallRecord toolCall = baseToolCall(run, stepRun, thinkAct, toolKey, serviceGroup, toolName, terminable);
        toolCall.setArgumentsJson(argumentsJson);
        toolCall.setErrorMessage(errorMessage);
        toolCall.setFinishedAt(LocalDateTime.now());
        return toolCallRecordRepository.save(toolCall);
    }

    private ToolCallRecord baseToolCall(
            AgentRun run,
            StepRunRecord stepRun,
            ThinkActRecord thinkAct,
            String toolKey,
            String serviceGroup,
            String toolName,
            Boolean terminable
    ) {
        ToolCallRecord toolCall = new ToolCallRecord();
        toolCall.setRunId(run.getId());
        toolCall.setStepRunId(stepRun.getId());
        toolCall.setThinkActRecordId(thinkAct == null ? null : thinkAct.getId());
        toolCall.setToolKey(toolKey);
        toolCall.setServiceGroup(serviceGroup);
        toolCall.setToolName(toolName);
        toolCall.setTerminable(terminable == null ? false : terminable);
        return toolCall;
    }
}
