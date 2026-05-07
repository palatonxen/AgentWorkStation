package com.example.agentworkstation.recorder.dto;

import com.example.agentworkstation.recorder.RunStatus;

import java.time.LocalDateTime;
import java.util.List;

public record ThinkActRecordResponse(
        String id,
        String runId,
        String stepRunId,
        Integer roundIndex,
        String modelInput,
        String modelOutput,
        String actionType,
        String actionSummary,
        String observation,
        RunStatus status,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        List<ToolCallRecordResponse> toolCalls
) {
}
