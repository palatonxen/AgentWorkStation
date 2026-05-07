package com.example.agentworkstation.tooling;

public record FuncAgentToolResult(
        String childRunId,
        String status,
        String finalResult,
        String errorMessage
) {
}
