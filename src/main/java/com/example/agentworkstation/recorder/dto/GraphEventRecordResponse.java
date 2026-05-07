package com.example.agentworkstation.recorder.dto;

import java.time.LocalDateTime;

public record GraphEventRecordResponse(
        String id,
        String runId,
        String graphId,
        String graphNodeId,
        String eventType,
        String stateBeforeJson,
        String stateDeltaJson,
        String stateAfterJson,
        String checkpointId,
        String errorMessage,
        LocalDateTime createdAt
) {
}
