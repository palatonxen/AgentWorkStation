package com.example.minilynxe.graph;

import com.example.minilynxe.template.FuncAgentStep;

import java.util.List;

public record TemplateGraphDefinition(
        String graphId,
        String graphVersion,
        String templateId,
        String templateName,
        List<StepNodeDefinition> stepNodes,
        String finalNodeId
) {

    public TemplateGraphDefinition {
        stepNodes = stepNodes == null ? List.of() : List.copyOf(stepNodes);
    }

    public record StepNodeDefinition(
            String nodeId,
            FuncAgentStep step
    ) {
    }
}
