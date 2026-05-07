package com.example.agentworkstation.publish.dto;

import java.time.LocalDateTime;

public record PublishedAgentResponse(
        String id,
        String templateId,
        String toolName,
        String serviceGroup,
        String description,
        String parameterSchemaJson,
        Boolean enabled,
        LocalDateTime publishedAt,
        LocalDateTime updatedAt
) {
}
