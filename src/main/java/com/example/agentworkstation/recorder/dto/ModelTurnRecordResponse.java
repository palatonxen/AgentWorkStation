package com.example.agentworkstation.recorder.dto;

import com.example.agentworkstation.recorder.RunStatus;

import java.time.LocalDateTime;

public record ModelTurnRecordResponse(
        String id,
        String runId,
        String stepRunId,
        String graphNodeId,
        Integer roundIndex,
        String modelName,
        String requestMessagesJson,
        String responseMessageJson,
        Boolean hasToolCalls,
        String finishReason,
        String tokenUsageJson,
        RunStatus status,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        Long durationMs
) {
}
