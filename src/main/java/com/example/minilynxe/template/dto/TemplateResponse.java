package com.example.minilynxe.template.dto;

import java.time.LocalDateTime;

public record TemplateResponse(
        String id,
        String name,
        String description,
        String outputSpec,
        Integer maxStepsPerAgent,
        int stepCount,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
