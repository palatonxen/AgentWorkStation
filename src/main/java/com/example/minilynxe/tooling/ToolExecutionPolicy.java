package com.example.minilynxe.tooling;

import com.example.minilynxe.exception.ToolNotAllowedException;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ToolExecutionPolicy {

    private final MiniToolCallbackRegistry registry;

    public ToolExecutionPolicy(MiniToolCallbackRegistry registry) {
        this.registry = registry;
    }

    public void assertAllowedByModelToolName(String modelToolName, List<String> allowedToolKeys) {
        if (!registry.isAllowedByModelToolName(modelToolName, allowedToolKeys)) {
            throw new ToolNotAllowedException("Tool is not allowed in current step: " + modelToolName);
        }
    }
}
