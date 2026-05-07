package com.example.agentworkstation.recorder.dto;

import java.time.LocalDateTime;
import com.example.agentworkstation.recorder.RunStatus;

public record ToolCallRecordResponse(
        String id,
        String runId,
        String stepRunId,
        String thinkActRecordId,
        String toolKey,
        String serviceGroup,
        String toolName,
        String modelToolName,
        String argumentsJson,
        String resultJson,
        String toolInputJson,
        String toolOutputJson,
        String toolContextJson,
        String errorMessage,
        String childRunId,
        Boolean terminable,
        RunStatus status,
        LocalDateTime calledAt,
        LocalDateTime finishedAt,
        Long durationMs
) {
}
