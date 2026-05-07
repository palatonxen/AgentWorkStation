package com.example.agentworkstation.template.dto;

import java.util.List;

public record CreateTemplateRequest(
        String name,
        String description,
        String outputSpec,
        Integer maxStepsPerAgent,
        List<StepRequest> steps
) {
}
