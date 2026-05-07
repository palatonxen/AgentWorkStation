package com.example.agentworkstation.recorder;

import com.example.agentworkstation.publish.PublishedFuncAgent;
import com.example.agentworkstation.runtime.InvocationSnapshot;
import com.example.agentworkstation.template.FuncAgentStep;
import com.example.agentworkstation.template.FuncAgentTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class ExecutionRecorder {

    private final AgentRunRepository agentRunRepository;
    private final StepRunRecordRepository stepRunRecordRepository;
    private final ThinkActRecordRepository thinkActRecordRepository;
    private final ToolCallRecordRepository toolCallRecordRepository;
    private final ModelTurnRecordRepository modelTurnRecordRepository;
    private final GraphEventRecordRepository graphEventRecordRepository;
    private final ObjectMapper objectMapper;

    public ExecutionRecorder(
            AgentRunRepository agentRunRepository,
            StepRunRecordRepository stepRunRecordRepository,
            ThinkActRecordRepository thinkActRecordRepository,
            ToolCallRecordRepository toolCallRecordRepository,
            ModelTurnRecordRepository modelTurnRecordRepository,
            GraphEventRecordRepository graphEventRecordRepository,
            ObjectMapper objectMapper
    ) {
        this.agentRunRepository = agentRunRepository;
        this.stepRunRecordRepository = stepRunRecordRepository;
        this.thinkActRecordRepository = thinkActRecordRepository;
        this.toolCallRecordRepository = toolCallRecordRepository;
        this.modelTurnRecordRepository = modelTurnRecordRepository;
        this.graphEventRecordRepository = graphEventRecordRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AgentRun createPendingRun(
            RunRecordContext context,
            FuncAgentTemplate template,
            PublishedFuncAgent published
    ) {
        InvocationSnapshot snapshot = new InvocationSnapshot(
                context == null ? null : context.currentRunId(),
                context == null ? null : context.rootRunId(),
                context == null ? null : context.parentRunId(),
                context == null ? null : context.currentRunId(),
                context == null ? 0 : context.runDepth(),
                null,
                null,
                null,
                context == null ? null : context.userInput(),
                readInputParams(context == null ? null : context.inputParamsJson()),
                template == null ? null : template.getId(),
                template == null ? null : template.getName(),
                published == null ? null : published.getId(),
                published == null ? null : published.getServiceGroup(),
                published == null ? null : published.getToolName(),
                null
        );
        return createPendingRun(snapshot, template, published);
    }

    @Transactional
    public AgentRun createPendingRun(
            InvocationSnapshot snapshot,
            FuncAgentTemplate template,
            PublishedFuncAgent published
    ) {
        AgentRun run = new AgentRun();
        String runId = firstNonBlank(snapshot == null ? null : snapshot.currentRunId(),
                snapshot == null ? null : snapshot.runId());
        if (runId != null) {
            run.setId(runId);
        }
        run.setStatus(RunStatus.PENDING);
        run.setRootRunId(snapshot == null ? null : snapshot.rootRunId());
        run.setParentRunId(snapshot == null ? null : snapshot.parentRunId());
        run.setCurrentRunId(snapshot == null ? null : snapshot.currentRunId());
        run.setRunDepth(snapshot == null || snapshot.runDepth() == null ? 0 : snapshot.runDepth());
        run.setUserInput(snapshot == null ? null : snapshot.userInput());
        run.setInputParamsJson(writeJson(snapshot == null ? Map.of() : snapshot.inputParams()));
        run.setTemplateId(firstNonBlank(snapshot == null ? null : snapshot.templateId(),
                template == null ? null : template.getId()));
        run.setTemplateName(firstNonBlank(snapshot == null ? null : snapshot.templateName(),
                template == null ? null : template.getName()));
        run.setPublishedAgentId(firstNonBlank(snapshot == null ? null : snapshot.publishedAgentId(),
                published == null ? null : published.getId()));
        run.setServiceGroup(firstNonBlank(snapshot == null ? null : snapshot.serviceGroup(),
                published == null ? null : published.getServiceGroup()));
        run.setToolName(firstNonBlank(snapshot == null ? null : snapshot.toolName(),
                published == null ? null : published.getToolName()));
        if (snapshot != null) {
            run.setRequestSource(snapshot.requestSource());
            run.setConversationId(snapshot.conversationId());
            run.setUploadKey(snapshot.uploadKey());
            run.setToolCallId(snapshot.toolCallId());
            run.setInvocationSnapshotJson(writeJson(snapshot));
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
    public AgentRun incrementModelCallCount(AgentRun run) {
        run.setTotalModelCalls((run.getTotalModelCalls() == null ? 0 : run.getTotalModelCalls()) + 1);
        return agentRunRepository.save(run);
    }

    @Transactional
    public AgentRun incrementToolCallCount(AgentRun run) {
        run.setTotalToolCalls((run.getTotalToolCalls() == null ? 0 : run.getTotalToolCalls()) + 1);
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
        stepRun.setGraphNodeId("step-" + step.getStepOrder());
        stepRun.setAgentType("FUNC_AGENT_STEP");
        stepRun.setAllowedToolsJson(writeJson(step.getAllowedToolKeys() == null ? List.of() : step.getAllowedToolKeys()));
        stepRun.setRequiredToolsJson(writeJson(step.getRequiredToolKeys() == null ? List.of() : step.getRequiredToolKeys()));
        stepRun.setAgentInput(context == null ? null : context.agentInput());
        stepRun.setStatus(RunStatus.RUNNING);
        return stepRunRecordRepository.save(stepRun);
    }

    @Transactional
    public StepRunRecord finishStep(StepRunRecord stepRun, String result) {
        stepRun.setStatus(RunStatus.COMPLETED);
        stepRun.setStepResult(result);
        stepRun.setFinishedAt(LocalDateTime.now());
        stepRun.setDurationMs(durationMs(stepRun.getStartedAt(), stepRun.getFinishedAt()));
        return stepRunRecordRepository.save(stepRun);
    }

    @Transactional
    public StepRunRecord failStep(StepRunRecord stepRun, String errorMessage) {
        stepRun.setStatus(RunStatus.FAILED);
        stepRun.setErrorMessage(errorMessage);
        stepRun.setFinishedAt(LocalDateTime.now());
        stepRun.setDurationMs(durationMs(stepRun.getStartedAt(), stepRun.getFinishedAt()));
        return stepRunRecordRepository.save(stepRun);
    }

    @Transactional
    public GraphEventRecord startGraphEvent(
            String runId,
            String graphId,
            String graphNodeId,
            String eventType,
            String stateBeforeJson
    ) {
        GraphEventRecord event = new GraphEventRecord();
        event.setRunId(runId);
        event.setGraphId(graphId);
        event.setGraphNodeId(graphNodeId);
        event.setEventType(eventType);
        event.setStateBeforeJson(stateBeforeJson);
        return graphEventRecordRepository.save(event);
    }

    @Transactional
    public GraphEventRecord finishGraphEvent(
            GraphEventRecord event,
            String stateDeltaJson,
            String stateAfterJson,
            String checkpointId
    ) {
        event.setStateDeltaJson(stateDeltaJson);
        event.setStateAfterJson(stateAfterJson);
        event.setCheckpointId(checkpointId);
        return graphEventRecordRepository.save(event);
    }

    @Transactional
    public GraphEventRecord failGraphEvent(
            GraphEventRecord event,
            String stateDeltaJson,
            String stateAfterJson,
            String errorMessage
    ) {
        event.setStateDeltaJson(stateDeltaJson);
        event.setStateAfterJson(stateAfterJson);
        event.setErrorMessage(errorMessage);
        return graphEventRecordRepository.save(event);
    }

    @Transactional
    public ModelTurnRecord startModelTurn(
            AgentRun run,
            StepRunRecord stepRun,
            String graphNodeId,
            Integer roundIndex,
            String modelName,
            String requestMessagesJson
    ) {
        ModelTurnRecord modelTurn = new ModelTurnRecord();
        modelTurn.setRunId(run.getId());
        modelTurn.setStepRunId(stepRun.getId());
        modelTurn.setGraphNodeId(graphNodeId);
        modelTurn.setRoundIndex(roundIndex);
        modelTurn.setModelName(modelName);
        modelTurn.setRequestMessagesJson(requestMessagesJson);
        modelTurn.setStatus(RunStatus.RUNNING);
        return modelTurnRecordRepository.save(modelTurn);
    }

    @Transactional
    public ModelTurnRecord finishModelTurn(
            ModelTurnRecord modelTurn,
            String responseMessageJson,
            Boolean hasToolCalls,
            String finishReason,
            String tokenUsageJson
    ) {
        modelTurn.setResponseMessageJson(responseMessageJson);
        modelTurn.setHasToolCalls(hasToolCalls == null ? false : hasToolCalls);
        modelTurn.setFinishReason(finishReason);
        modelTurn.setTokenUsageJson(tokenUsageJson);
        modelTurn.setStatus(RunStatus.COMPLETED);
        modelTurn.setFinishedAt(LocalDateTime.now());
        modelTurn.setDurationMs(durationMs(modelTurn.getStartedAt(), modelTurn.getFinishedAt()));
        return modelTurnRecordRepository.save(modelTurn);
    }

    @Transactional
    public ModelTurnRecord failModelTurn(ModelTurnRecord modelTurn, String errorMessage) {
        modelTurn.setResponseMessageJson(writeJson(Map.of("error", errorMessage == null ? "" : errorMessage)));
        modelTurn.setStatus(RunStatus.FAILED);
        modelTurn.setFinishedAt(LocalDateTime.now());
        modelTurn.setDurationMs(durationMs(modelTurn.getStartedAt(), modelTurn.getFinishedAt()));
        return modelTurnRecordRepository.save(modelTurn);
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
        toolCall.setToolInputJson(argumentsJson);
        toolCall.setResultJson(resultJson);
        toolCall.setToolOutputJson(resultJson);
        toolCall.setStatus(RunStatus.COMPLETED);
        toolCall.setFinishedAt(LocalDateTime.now());
        toolCall.setDurationMs(durationMs(toolCall.getCalledAt(), toolCall.getFinishedAt()));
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
        toolCall.setToolInputJson(argumentsJson);
        toolCall.setErrorMessage(errorMessage);
        toolCall.setStatus(RunStatus.FAILED);
        toolCall.setFinishedAt(LocalDateTime.now());
        toolCall.setDurationMs(durationMs(toolCall.getCalledAt(), toolCall.getFinishedAt()));
        return toolCallRecordRepository.save(toolCall);
    }

    @Transactional
    public ToolCallRecord startToolCall(
            String runId,
            String stepRunId,
            String thinkActRecordId,
            String toolKey,
            String serviceGroup,
            String toolName,
            String argumentsJson,
            Boolean terminable
    ) {
        return startToolCall(
                runId,
                stepRunId,
                thinkActRecordId,
                toolKey,
                toolName,
                serviceGroup,
                toolName,
                argumentsJson,
                null,
                terminable
        );
    }

    @Transactional
    public ToolCallRecord startToolCall(
            String runId,
            String stepRunId,
            String thinkActRecordId,
            String toolKey,
            String modelToolName,
            String serviceGroup,
            String toolName,
            String toolInputJson,
            String toolContextJson,
            Boolean terminable
    ) {
        ToolCallRecord toolCall = new ToolCallRecord();
        toolCall.setRunId(runId);
        toolCall.setStepRunId(stepRunId);
        toolCall.setThinkActRecordId(thinkActRecordId);
        toolCall.setToolKey(toolKey);
        toolCall.setModelToolName(modelToolName);
        toolCall.setServiceGroup(serviceGroup);
        toolCall.setToolName(toolName);
        toolCall.setArgumentsJson(toolInputJson);
        toolCall.setToolInputJson(toolInputJson);
        toolCall.setToolContextJson(toolContextJson);
        toolCall.setTerminable(terminable == null ? false : terminable);
        toolCall.setStatus(RunStatus.RUNNING);
        return toolCallRecordRepository.save(toolCall);
    }

    @Transactional
    public ToolCallRecord finishToolCall(ToolCallRecord toolCall, String resultJson) {
        preserveChildRunId(toolCall);
        toolCall.setResultJson(resultJson);
        toolCall.setToolOutputJson(resultJson);
        toolCall.setStatus(RunStatus.COMPLETED);
        toolCall.setFinishedAt(LocalDateTime.now());
        toolCall.setDurationMs(durationMs(toolCall.getCalledAt(), toolCall.getFinishedAt()));
        return toolCallRecordRepository.save(toolCall);
    }

    @Transactional
    public ToolCallRecord failToolCall(ToolCallRecord toolCall, String errorMessage) {
        preserveChildRunId(toolCall);
        toolCall.setErrorMessage(errorMessage);
        toolCall.setStatus(RunStatus.FAILED);
        toolCall.setFinishedAt(LocalDateTime.now());
        toolCall.setDurationMs(durationMs(toolCall.getCalledAt(), toolCall.getFinishedAt()));
        return toolCallRecordRepository.save(toolCall);
    }

    @Transactional
    public ToolCallRecord attachChildRun(String toolCallRecordId, String childRunId) {
        ToolCallRecord toolCall = toolCallRecordRepository.findById(toolCallRecordId)
                .orElseThrow(() -> new IllegalArgumentException("Tool call record not found: " + toolCallRecordId));
        toolCall.setChildRunId(childRunId);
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
        toolCall.setModelToolName(toolName);
        toolCall.setServiceGroup(serviceGroup);
        toolCall.setToolName(toolName);
        toolCall.setTerminable(terminable == null ? false : terminable);
        toolCall.setStatus(RunStatus.RUNNING);
        return toolCall;
    }

    private void preserveChildRunId(ToolCallRecord toolCall) {
        if (toolCall == null || toolCall.getChildRunId() != null || toolCall.getId() == null) {
            return;
        }
        toolCallRecordRepository.findById(toolCall.getId())
                .map(ToolCallRecord::getChildRunId)
                .ifPresent(toolCall::setChildRunId);
    }

    private Long durationMs(LocalDateTime startedAt, LocalDateTime finishedAt) {
        if (startedAt == null || finishedAt == null) {
            return null;
        }
        return Duration.between(startedAt, finishedAt).toMillis();
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            return "{}";
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readInputParams(String inputParamsJson) {
        if (inputParamsJson == null || inputParamsJson.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(inputParamsJson, Map.class);
        } catch (Exception exception) {
            return Map.of();
        }
    }

    private String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        return second == null || second.isBlank() ? null : second;
    }
}
