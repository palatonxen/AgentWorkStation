package com.example.minilynxe.executor.dto;

import com.example.minilynxe.recorder.RunStatus;

public record RunSubmitResponse(
        String runId,
        String rootRunId,
        RunStatus status,
        String message
) {
}
