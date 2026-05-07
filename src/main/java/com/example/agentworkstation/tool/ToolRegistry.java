package com.example.agentworkstation.tool;

import com.example.agentworkstation.exception.ToolNotFoundException;
import com.example.agentworkstation.tooling.AgentToolCallbackRegistry;
import com.example.agentworkstation.tooling.ToolIdentity;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ToolRegistry {

    private final Map<String, ToolDescriptor> tools = new LinkedHashMap<>();

    public ToolRegistry(AgentToolCallbackRegistry toolCallbackRegistry) {
        toolCallbackRegistry.listToolIdentities().forEach(this::register);
    }

    public List<ToolDescriptor> listTools() {
        return tools.values().stream().toList();
    }

    public boolean exists(String toolKey) {
        return tools.containsKey(toolKey);
    }

    public ToolDescriptor getDescriptor(String toolKey) {
        ToolDescriptor descriptor = tools.get(toolKey);
        if (descriptor == null) {
            throw new ToolNotFoundException("Unknown toolKey: " + toolKey);
        }
        return descriptor;
    }

    public void validateAllowedToolKeys(List<String> allowedToolKeys) {
        if (allowedToolKeys == null) {
            return;
        }
        for (String toolKey : allowedToolKeys) {
            if (!exists(toolKey)) {
                throw new ToolNotFoundException("Unknown toolKey: " + toolKey);
            }
        }
    }

    public boolean isAllowed(String toolKey, List<String> allowedToolKeys) {
        return exists(toolKey) && allowedToolKeys != null && allowedToolKeys.contains(toolKey);
    }

    private void register(ToolIdentity identity) {
        tools.put(identity.toolKey(), new ToolDescriptor(
                identity.toolKey(),
                identity.serviceGroup(),
                identity.toolName(),
                identity.description(),
                identity.terminable(),
                identity.enabled()
        ));
    }
}
