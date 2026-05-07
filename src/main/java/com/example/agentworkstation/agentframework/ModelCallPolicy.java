package com.example.agentworkstation.agentframework;

import com.example.agentworkstation.exception.ToolNotAllowedException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class ModelCallPolicy {

    private final AgentRuntimeProperties runtimeProperties;

    public ModelCallPolicy(AgentRuntimeProperties runtimeProperties) {
        this.runtimeProperties = runtimeProperties;
    }

    public String resolveModel(String requestedModelName) {
        // Step 可以指定模型；未指定时使用默认模型，但最终都必须命中允许列表。
        String modelName = StringUtils.hasText(requestedModelName)
                ? requestedModelName.trim()
                : runtimeProperties.defaultModel();
        if (!runtimeProperties.allowedModels().contains(modelName)) {
            throw new ToolNotAllowedException("Model is not allowed: " + modelName);
        }
        return modelName;
    }
}
