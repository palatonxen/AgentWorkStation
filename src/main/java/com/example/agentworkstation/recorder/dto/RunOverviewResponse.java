package com.example.agentworkstation.recorder.dto;

import com.example.agentworkstation.recorder.RunStatus;

import java.time.LocalDateTime;

public record RunOverviewResponse(
        String id,
        String rootRunId,
        String parentRunId,
        String currentRunId,
        Integer runDepth,
        String templateId,
        String templateName,
        String publishedAgentId,
        String serviceGroup,
        String toolName,
        String requestSource,
        String conversationId,
        String uploadKey,
        String toolCallId,
        String graphId,
        String graphVersion,
        String modelProvider,
        String modelName,
        Integer totalModelCalls,
        Integer totalToolCalls,
        RunStatus status,
        String userInput,
        String inputParamsJson,
        String finalResult,
        String errorMessage,
        LocalDateTime startedAt,
        LocalDateTime finishedAt
) {
}
