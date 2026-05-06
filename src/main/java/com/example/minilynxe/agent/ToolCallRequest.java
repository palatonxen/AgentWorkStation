package com.example.minilynxe.agent;

import java.util.Map;

/**
 * Legacy JSON tool-call request shape.
 * New runtime code must use Spring AI ToolCallback and ToolCallingManager.
 */
@Deprecated(since = "0.2.0", forRemoval = true)
public record ToolCallRequest(
        String toolKey,
        Map<String, Object> arguments,
        String actionSummary
) {
}
