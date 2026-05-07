package com.example.agentworkstation.recorder.dto;

import com.example.agentworkstation.recorder.RunStatus;

import java.time.LocalDateTime;
import java.util.List;

public record StepRunRecordResponse(
        String id,
        String runId,
        Integer stepOrder,
        String agentName,
        String instruction,
        String modelName,
        String graphNodeId,
        String agentType,
        String allowedToolsJson,
        String requiredToolsJson,
        String agentInput,
        String stepResult,
        String errorMessage,
        RunStatus status,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        Long durationMs,
        List<ThinkActRecordResponse> thinkActs
) {
}
