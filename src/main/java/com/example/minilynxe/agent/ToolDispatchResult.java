package com.example.minilynxe.agent;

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
