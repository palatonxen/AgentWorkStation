package com.example.minilynxe.agentframework;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AgentRuntimeProperties {

    private final String defaultModel;
    private final int maxRounds;

    public AgentRuntimeProperties(
            @Value("${mini-lynxe.llm.default-model:qwen-plus}") String defaultModel,
            @Value("${mini-lynxe.agent-runtime.max-rounds:4}") int maxRounds
    ) {
        this.defaultModel = defaultModel;
        this.maxRounds = Math.max(1, maxRounds);
    }

    public String defaultModel() {
        return defaultModel;
    }

    public int maxRounds() {
        return maxRounds;
    }
}
