package com.example.agentworkstation.agentframework;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

@Component
public class AgentRuntimeProperties {

    private final String defaultModel;
    private final List<String> allowedModels;
    private final int maxRounds;

    public AgentRuntimeProperties(
            @Value("${agent-workstation.llm.default-model:qwen-plus}") String defaultModel,
            @Value("${agent-workstation.llm.allowed-models:qwen-plus}") String allowedModels,
            @Value("${agent-workstation.agent-runtime.max-rounds:4}") int maxRounds
    ) {
        this.defaultModel = defaultModel == null || defaultModel.isBlank() ? "qwen-plus" : defaultModel.trim();
        this.allowedModels = parseAllowedModels(allowedModels, this.defaultModel);
        this.maxRounds = Math.max(1, maxRounds);
    }

    public String defaultModel() {
        return defaultModel;
    }

    public List<String> allowedModels() {
        return allowedModels;
    }

    public int maxRounds() {
        return maxRounds;
    }

    private List<String> parseAllowedModels(String value, String fallbackDefaultModel) {
        List<String> parsed = value == null ? List.of() : Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(model -> !model.isBlank())
                .distinct()
                .toList();
        if (parsed.isEmpty()) {
            return List.of(fallbackDefaultModel);
        }
        return parsed;
    }
}
