package com.example.agentworkstation.publish.dto;

public record PublishAgentRequest(
        String templateId,
        String toolName,
        String serviceGroup,
        String description,
        String parameterSchemaJson,
        Boolean enabled
) {
}
