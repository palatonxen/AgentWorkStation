package com.example.agentworkstation.tool;

public record ToolDescriptor(
        String toolKey,
        String serviceGroup,
        String toolName,
        String description,
        boolean terminable,
        boolean enabled
) {
}
