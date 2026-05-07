package com.example.agentworkstation.template.dto;

import java.time.LocalDateTime;
import java.util.List;

public record TemplateDetailResponse(
        String id,
        String name,
        String description,
        String outputSpec,
        Integer maxStepsPerAgent,
        List<StepResponse> steps,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
