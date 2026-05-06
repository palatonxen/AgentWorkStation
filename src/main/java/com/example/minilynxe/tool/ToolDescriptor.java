package com.example.minilynxe.tool;

public record ToolDescriptor(
        String toolKey,
        String serviceGroup,
        String toolName,
        String description,
        boolean terminable,
        boolean enabled
) {
}
