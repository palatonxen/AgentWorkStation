package com.example.minilynxe.agent;

import java.util.Map;

public record ToolCallRequest(
        String toolKey,
        Map<String, Object> arguments,
        String actionSummary
) {
}
