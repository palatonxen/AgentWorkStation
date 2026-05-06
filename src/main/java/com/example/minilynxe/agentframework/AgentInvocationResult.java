package com.example.minilynxe.agentframework;

public record AgentInvocationResult(
        String finalText,
        int modelCallCount,
        int toolCallCount,
        boolean terminableToolCalled,
        String terminationFinalAnswer
) {
}
