package com.example.minilynxe.recorder.dto;

import java.time.LocalDateTime;

public record ToolCallRecordResponse(
        String id,
        String runId,
        String stepRunId,
        String thinkActRecordId,
        String toolKey,
        String serviceGroup,
        String toolName,
        String argumentsJson,
        String resultJson,
        String errorMessage,
        Boolean terminable,
        LocalDateTime calledAt,
        LocalDateTime finishedAt
) {
}
