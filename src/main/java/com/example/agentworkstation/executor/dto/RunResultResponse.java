package com.example.agentworkstation.executor.dto;

import com.example.agentworkstation.recorder.RunStatus;

public record RunResultResponse(
        String runId,
        RunStatus status,
        String finalResult,
        String errorMessage
) {
}
