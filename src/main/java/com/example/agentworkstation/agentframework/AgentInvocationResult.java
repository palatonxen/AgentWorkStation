package com.example.agentworkstation.agentframework;

public record AgentInvocationResult(
        String finalText,
        int modelCallCount,
        int toolCallCount,
        boolean terminableToolCalled,
        String terminationFinalAnswer
) {
}
