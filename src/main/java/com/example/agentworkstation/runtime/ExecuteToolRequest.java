package com.example.agentworkstation.runtime;

import java.util.Map;

public record ExecuteToolRequest(
        RequestSource requestSource,
        String conversationId,
        String uploadKey,
        String userInput,
        Map<String, Object> inputParams
) {
}
