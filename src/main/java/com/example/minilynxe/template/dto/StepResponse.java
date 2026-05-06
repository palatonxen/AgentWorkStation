package com.example.minilynxe.template.dto;

import java.util.List;

public record StepResponse(
        String id,
        Integer stepOrder,
        String agentName,
        String instruction,
        String modelName,
        String expectedOutput,
        List<String> allowedToolKeys,
        List<String> requiredToolKeys,
        String toolChoicePolicy,
        String outputContractJson
) {
}
