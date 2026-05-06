package com.example.minilynxe.recorder;

import com.example.minilynxe.exception.NotFoundException;
import com.example.minilynxe.recorder.dto.RunDetailResponse;
import com.example.minilynxe.recorder.dto.StepRunRecordResponse;
import com.example.minilynxe.recorder.dto.ThinkActRecordResponse;
import com.example.minilynxe.recorder.dto.ToolCallRecordResponse;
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

    public RunDetailQueryService(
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

    @Transactional(readOnly = true)
    public RunDetailResponse getRunDetail(String runId) {
        AgentRun run = agentRunRepository.findById(runId)
                .orElseThrow(() -> new NotFoundException("Agent run not found: " + runId));

        List<StepRunRecord> steps = stepRunRecordRepository.findByRunIdOrderByStepOrderAscStartedAtAsc(runId);
        List<ThinkActRecord> thinkActs = thinkActRecordRepository.findByRunIdOrderByRoundIndexAscStartedAtAsc(runId);
        List<ToolCallRecord> toolCalls = toolCallRecordRepository.findByRunIdOrderByCalledAtAsc(runId);

        Map<String, List<ToolCallRecord>> toolCallsByThinkActId = toolCalls.stream()
                .filter(toolCall -> toolCall.getThinkActRecordId() != null)
                .collect(Collectors.groupingBy(ToolCallRecord::getThinkActRecordId));

        Map<String, List<ThinkActRecord>> thinkActsByStepRunId = thinkActs.stream()
                .collect(Collectors.groupingBy(ThinkActRecord::getStepRunId));

        List<StepRunRecordResponse> stepResponses = steps.stream()
                .map(step -> toStepResponse(step, thinkActsByStepRunId, toolCallsByThinkActId))
                .toList();

        return toRunResponse(run, stepResponses);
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
                step.getAgentInput(),
                step.getStepResult(),
                step.getErrorMessage(),
                step.getStatus(),
                step.getStartedAt(),
                step.getFinishedAt(),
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
                toolCall.getArgumentsJson(),
                toolCall.getResultJson(),
                toolCall.getErrorMessage(),
                toolCall.getTerminable(),
                toolCall.getCalledAt(),
                toolCall.getFinishedAt()
        );
    }

    private RunDetailResponse toRunResponse(AgentRun run, List<StepRunRecordResponse> steps) {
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
                run.getStatus(),
                run.getUserInput(),
                run.getInputParamsJson(),
                run.getFinalResult(),
                run.getErrorMessage(),
                run.getStartedAt(),
                run.getFinishedAt(),
                steps
        );
    }
}
