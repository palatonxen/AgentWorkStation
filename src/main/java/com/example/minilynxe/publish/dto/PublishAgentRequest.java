package com.example.minilynxe.publish.dto;

public record PublishAgentRequest(
        String templateId,
        String toolName,
        String serviceGroup,
        String description,
        String parameterSchemaJson,
        Boolean enabled
) {
}
