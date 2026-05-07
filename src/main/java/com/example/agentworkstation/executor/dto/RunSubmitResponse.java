package com.example.agentworkstation.executor.dto;

import com.example.agentworkstation.recorder.RunStatus;

public record RunSubmitResponse(
        String runId,
        String rootRunId,
        RunStatus status,
        String message
) {
}
