package com.example.minilynxe.agent;

/**
 * Legacy result type for ToolCallDispatcher.
 * New runtime code must record Spring AI native tool calls directly.
 */
@Deprecated(since = "0.2.0", forRemoval = true)
public record ToolDispatchResult(
        boolean success,
        boolean terminable,
        String observation,
        String finalResult,
        String errorMessage
) {

    public static ToolDispatchResult success(String observation, boolean terminable, String finalResult) {
        return new ToolDispatchResult(true, terminable, observation, finalResult, null);
    }

    public static ToolDispatchResult failed(String errorMessage) {
        return new ToolDispatchResult(false, false, null, null, errorMessage);
    }
}
