package com.example.minilynxe.tooling;

public record ToolIdentity(
        String toolKey,
        String modelToolName,
        String serviceGroup,
        String toolName,
        String description,
        boolean terminable,
        boolean enabled
) {
}
