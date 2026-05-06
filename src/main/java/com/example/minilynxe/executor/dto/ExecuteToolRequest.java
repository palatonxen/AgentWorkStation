package com.example.minilynxe.executor.dto;

import com.example.minilynxe.runtime.RequestSource;

import java.util.Map;

public record ExecuteToolRequest(
        String serviceGroup,
        String toolName,
        String input,
        Map<String, Object> inputParams,
        RequestSource requestSource,
        String conversationId,
        String uploadKey
) {
}
