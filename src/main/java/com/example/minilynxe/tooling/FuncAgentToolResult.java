package com.example.minilynxe.tooling;

public record FuncAgentToolResult(
        String childRunId,
        String status,
        String finalResult,
        String errorMessage
) {
}
