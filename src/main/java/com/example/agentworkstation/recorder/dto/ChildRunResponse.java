package com.example.agentworkstation.recorder.dto;

import com.example.agentworkstation.recorder.RunStatus;

import java.time.LocalDateTime;

public record ChildRunResponse(
        String id,
        String rootRunId,
        String parentRunId,
        String currentRunId,
        Integer runDepth,
        String serviceGroup,
        String toolName,
        String toolCallId,
        RunStatus status,
        String finalResult,
        String errorMessage,
        LocalDateTime startedAt,
        LocalDateTime finishedAt
) {
}
