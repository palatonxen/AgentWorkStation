package com.example.minilynxe.recorder.dto;

import com.example.minilynxe.recorder.RunStatus;

import java.time.LocalDateTime;
import java.util.List;

public record RunDetailResponse(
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
        RunStatus status,
        String userInput,
        String inputParamsJson,
        String finalResult,
        String errorMessage,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        List<StepRunRecordResponse> steps
) {
}
