package com.example.agentworkstation.llm;

public record RealToolCallingResult(
        String runId,
        String stepRunId,
        String finalText,
        String model,
        int modelCallCount,
        int toolCallCount
) {
}
