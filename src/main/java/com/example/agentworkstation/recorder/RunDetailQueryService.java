package com.example.agentworkstation.recorder;

import com.example.agentworkstation.exception.NotFoundException;
import com.example.agentworkstation.recorder.dto.ChildRunResponse;
import com.example.agentworkstation.recorder.dto.GraphEventRecordResponse;
import com.example.agentworkstation.recorder.dto.ModelTurnRecordResponse;
import com.example.agentworkstation.recorder.dto.RunDetailResponse;
import com.example.agentworkstation.recorder.dto.RunOverviewResponse;
import com.example.agentworkstation.recorder.dto.StepRunRecordResponse;
import com.example.agentworkstation.recorder.dto.ThinkActRecordResponse;
import com.example.agentworkstation.recorder.dto.ToolCallRecordResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class RunDetailQueryService {

    private final AgentRunRepository agentRunRepository;
    private final StepRunRecordRepository stepRunRecordRepository;
    private final ThinkActRecordRepository thinkActRecordRepository;
    private final ToolCallRecordRepository toolCallRecordRepository;
    private final ModelTurnRecordRepository modelTurnRecordRepository;
    private final GraphEventRecordRepository graphEventRecordRepository;
    private final ObjectMapper objectMapper;

    public RunDetailQueryService(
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

    @Transactional(readOnly = true)
    public RunDetailResponse getRunDetail(String runId) {
        AgentRun run = agentRunRepository.findById(runId)
                .orElseThrow(() -> new NotFoundException("Agent run not found: " + runId));

        List<StepRunRecord> steps = stepRunRecordRepository.findByRunIdOrderByStepOrderAscStartedAtAsc(runId);
        List<ThinkActRecord> thinkActs = thinkActRecordRepository.findByRunIdOrderByRoundIndexAscStartedAtAsc(runId);
        List<ToolCallRecord> toolCalls = toolCallRecordRepository.findByRunIdOrderByCalledAtAsc(runId);
        List<ModelTurnRecord> modelTurns = modelTurnRecordRepository.findByRunIdOrderByRoundIndexAscStartedAtAsc(runId);
        List<GraphEventRecord> graphEvents = graphEventRecordRepository.findByRunIdOrderByCreatedAtAsc(runId);
        List<AgentRun> childRuns = agentRunRepository.findByParentRunIdOrderByStartedAtAsc(runId);

        Map<String, List<ToolCallRecord>> toolCallsByThinkActId = toolCalls.stream()
                .filter(toolCall -> toolCall.getThinkActRecordId() != null)
                .collect(Collectors.groupingBy(ToolCallRecord::getThinkActRecordId));

        Map<String, List<ThinkActRecord>> thinkActsByStepRunId = thinkActs.stream()
                .collect(Collectors.groupingBy(ThinkActRecord::getStepRunId));

        List<StepRunRecordResponse> stepResponses = steps.stream()
                .map(step -> toStepResponse(step, thinkActsByStepRunId, toolCallsByThinkActId))
                .toList();

        return toRunResponse(
                run,
                stepResponses,
                graphEvents.stream().map(this::toGraphEventResponse).toList(),
                modelTurns.stream().map(this::toModelTurnResponse).toList(),
                toolCalls.stream().map(this::toToolCallResponse).toList(),
                childRuns.stream().map(this::toChildRunResponse).toList()
        );
    }

    private StepRunRecordResponse toStepResponse(
            StepRunRecord step,
            Map<String, List<ThinkActRecord>> thinkActsByStepRunId,
            Map<String, List<ToolCallRecord>> toolCallsByThinkActId
    ) {
        List<ThinkActRecordResponse> thinkActResponses = thinkActsByStepRunId
                .getOrDefault(step.getId(), List.of())
                .stream()
                .sorted(Comparator.comparing(ThinkActRecord::getRoundIndex)
                        .thenComparing(ThinkActRecord::getStartedAt))
                .map(thinkAct -> toThinkActResponse(thinkAct, toolCallsByThinkActId))
                .toList();

        return new StepRunRecordResponse(
                step.getId(),
                step.getRunId(),
                step.getStepOrder(),
                step.getAgentName(),
                step.getInstruction(),
                step.getModelName(),
                step.getGraphNodeId(),
                step.getAgentType(),
                step.getAllowedToolsJson(),
                step.getRequiredToolsJson(),
                step.getAgentInput(),
                step.getStepResult(),
                step.getErrorMessage(),
                step.getStatus(),
                step.getStartedAt(),
                step.getFinishedAt(),
                step.getDurationMs(),
                thinkActResponses
        );
    }

    private ThinkActRecordResponse toThinkActResponse(
            ThinkActRecord thinkAct,
            Map<String, List<ToolCallRecord>> toolCallsByThinkActId
    ) {
        List<ToolCallRecordResponse> toolCallResponses = toolCallsByThinkActId
                .getOrDefault(thinkAct.getId(), List.of())
                .stream()
                .sorted(Comparator.comparing(ToolCallRecord::getCalledAt))
                .map(this::toToolCallResponse)
                .toList();

        return new ThinkActRecordResponse(
                thinkAct.getId(),
                thinkAct.getRunId(),
                thinkAct.getStepRunId(),
                thinkAct.getRoundIndex(),
                thinkAct.getModelInput(),
                thinkAct.getModelOutput(),
                thinkAct.getActionType(),
                thinkAct.getActionSummary(),
                thinkAct.getObservation(),
                thinkAct.getStatus(),
                thinkAct.getStartedAt(),
                thinkAct.getFinishedAt(),
                toolCallResponses
        );
    }

    private ToolCallRecordResponse toToolCallResponse(ToolCallRecord toolCall) {
        return new ToolCallRecordResponse(
                toolCall.getId(),
                toolCall.getRunId(),
                toolCall.getStepRunId(),
                toolCall.getThinkActRecordId(),
                toolCall.getToolKey(),
                toolCall.getServiceGroup(),
                toolCall.getToolName(),
                toolCall.getModelToolName(),
                toolCall.getArgumentsJson(),
                toolCall.getResultJson(),
                toolCall.getToolInputJson(),
                toolCall.getToolOutputJson(),
                toolCall.getToolContextJson(),
                toolCall.getErrorMessage(),
                toolCall.getChildRunId(),
                toolCall.getTerminable(),
                toolCall.getStatus(),
                toolCall.getCalledAt(),
                toolCall.getFinishedAt(),
                toolCall.getDurationMs()
        );
    }

    private ModelTurnRecordResponse toModelTurnResponse(ModelTurnRecord modelTurn) {
        return new ModelTurnRecordResponse(
                modelTurn.getId(),
                modelTurn.getRunId(),
                modelTurn.getStepRunId(),
                modelTurn.getGraphNodeId(),
                modelTurn.getRoundIndex(),
                modelTurn.getModelName(),
                modelTurn.getRequestMessagesJson(),
                modelTurn.getResponseMessageJson(),
                modelTurn.getHasToolCalls(),
                modelTurn.getFinishReason(),
                modelTurn.getTokenUsageJson(),
                modelTurn.getStatus(),
                modelTurn.getStartedAt(),
                modelTurn.getFinishedAt(),
                modelTurn.getDurationMs()
        );
    }

    private GraphEventRecordResponse toGraphEventResponse(GraphEventRecord graphEvent) {
        return new GraphEventRecordResponse(
                graphEvent.getId(),
                graphEvent.getRunId(),
                graphEvent.getGraphId(),
                graphEvent.getGraphNodeId(),
                graphEvent.getEventType(),
                graphEvent.getStateBeforeJson(),
                graphEvent.getStateDeltaJson(),
                graphEvent.getStateAfterJson(),
                graphEvent.getCheckpointId(),
                graphEvent.getErrorMessage(),
                graphEvent.getCreatedAt()
        );
    }

    private ChildRunResponse toChildRunResponse(AgentRun run) {
        return new ChildRunResponse(
                run.getId(),
                run.getRootRunId(),
                run.getParentRunId(),
                run.getCurrentRunId(),
                run.getRunDepth(),
                run.getServiceGroup(),
                run.getToolName(),
                run.getToolCallId(),
                run.getStatus(),
                run.getFinalResult(),
                run.getErrorMessage(),
                run.getStartedAt(),
                run.getFinishedAt()
        );
    }

    private RunDetailResponse toRunResponse(
            AgentRun run,
            List<StepRunRecordResponse> steps,
            List<GraphEventRecordResponse> graphEvents,
            List<ModelTurnRecordResponse> modelTurns,
            List<ToolCallRecordResponse> toolCalls,
            List<ChildRunResponse> childRuns
    ) {
        RunOverviewResponse runOverview = toRunOverview(run);
        return new RunDetailResponse(
                run.getId(),
                run.getRootRunId(),
                run.getParentRunId(),
                run.getCurrentRunId(),
                run.getRunDepth(),
                run.getTemplateId(),
                run.getTemplateName(),
                run.getPublishedAgentId(),
                run.getServiceGroup(),
                run.getToolName(),
                run.getRequestSource() == null ? null : run.getRequestSource().name(),
                run.getConversationId(),
                run.getUploadKey(),
                run.getToolCallId(),
                run.getInvocationSnapshotJson(),
                run.getGraphId(),
                run.getGraphVersion(),
                run.getModelProvider(),
                run.getModelName(),
                run.getTotalModelCalls(),
                run.getTotalToolCalls(),
                run.getStatus(),
                run.getUserInput(),
                run.getInputParamsJson(),
                run.getFinalResult(),
                run.getErrorMessage(),
                run.getStartedAt(),
                run.getFinishedAt(),
                steps,
                graphEvents,
                modelTurns,
                toolCalls,
                childRuns,
                runOverview,
                readJsonObject(run.getInvocationSnapshotJson())
        );
    }

    private RunOverviewResponse toRunOverview(AgentRun run) {
        return new RunOverviewResponse(
                run.getId(),
                run.getRootRunId(),
                run.getParentRunId(),
                run.getCurrentRunId(),
                run.getRunDepth(),
                run.getTemplateId(),
                run.getTemplateName(),
                run.getPublishedAgentId(),
                run.getServiceGroup(),
                run.getToolName(),
                run.getRequestSource() == null ? null : run.getRequestSource().name(),
                run.getConversationId(),
                run.getUploadKey(),
                run.getToolCallId(),
                run.getGraphId(),
                run.getGraphVersion(),
                run.getModelProvider(),
                run.getModelName(),
                run.getTotalModelCalls(),
                run.getTotalToolCalls(),
                run.getStatus(),
                run.getUserInput(),
                run.getInputParamsJson(),
                run.getFinalResult(),
                run.getErrorMessage(),
                run.getStartedAt(),
                run.getFinishedAt()
        );
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readJsonObject(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            Object value = objectMapper.readValue(json, Object.class);
            if (value instanceof Map<?, ?> map) {
                return (Map<String, Object>) map;
            }
        } catch (Exception ignored) {
            return Map.of();
        }
        return Map.of();
    }
}
