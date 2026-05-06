package com.example.minilynxe.agent;

public record MiniAgentResult(
        boolean success,
        String content,
        boolean terminated,
        String finalResult,
        String errorMessage
) {

    public static MiniAgentResult completed(String content) {
        return new MiniAgentResult(true, content, false, null, null);
    }

    public static MiniAgentResult terminated(String finalResult) {
        return new MiniAgentResult(true, null, true, finalResult, null);
    }

    public static MiniAgentResult failed(String errorMessage) {
        return new MiniAgentResult(false, null, false, null, errorMessage);
    }
}
