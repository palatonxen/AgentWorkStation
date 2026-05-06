package com.example.minilynxe.orchestration;

public record StepExecutionResult(
        String content,
        boolean success,
        boolean terminated,
        String finalResult,
        String errorMessage
) {

    public static StepExecutionResult success(String content) {
        return new StepExecutionResult(content, true, false, null, null);
    }

    public static StepExecutionResult terminated(String content, String finalResult) {
        return new StepExecutionResult(content, true, true, finalResult, null);
    }

    public static StepExecutionResult failed(String errorMessage) {
        return new StepExecutionResult(null, false, false, null, errorMessage);
    }
}
