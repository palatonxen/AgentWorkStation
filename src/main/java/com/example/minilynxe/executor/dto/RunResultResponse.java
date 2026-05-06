package com.example.minilynxe.executor.dto;

import com.example.minilynxe.recorder.RunStatus;

public record RunResultResponse(
        String runId,
        RunStatus status,
        String finalResult,
        String errorMessage
) {
}
