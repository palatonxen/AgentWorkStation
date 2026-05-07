package com.example.agentworkstation.tooling;

import com.example.agentworkstation.exception.ToolNotFoundException;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class AgentToolCallbackRegistry {

    private final Map<String, ToolIdentity> identitiesByToolKey = new LinkedHashMap<>();
    private final Map<String, ToolIdentity> identitiesByModelToolName = new LinkedHashMap<>();
    private final Map<String, ToolCallback> callbacksByToolKey = new LinkedHashMap<>();

    public AgentToolCallbackRegistry(BuiltinToolCallbacks builtinToolCallbacks) {
        for (BuiltinToolCallbacks.RegisteredCallback registered : builtinToolCallbacks.callbacks()) {
            ToolIdentity identity = registered.identity();
            identitiesByToolKey.put(identity.toolKey(), identity);
            identitiesByModelToolName.put(identity.modelToolName(), identity);
            callbacksByToolKey.put(identity.toolKey(), registered.callback());
        }
    }

    public ToolCallback[] resolveCallbacks(List<String> allowedToolKeys) {
        validateAllowedToolKeys(allowedToolKeys);
        if (allowedToolKeys == null || allowedToolKeys.isEmpty()) {
            return new ToolCallback[0];
        }
        return allowedToolKeys.stream()
                .map(callbacksByToolKey::get)
                .toArray(ToolCallback[]::new);
    }

    public void validateAllowedToolKeys(List<String> allowedToolKeys) {
        if (allowedToolKeys == null) {
            return;
        }
        for (String toolKey : allowedToolKeys) {
            ToolIdentity identity = identitiesByToolKey.get(toolKey);
            if (identity == null || !identity.enabled()) {
                throw new ToolNotFoundException("Unknown toolKey: " + toolKey);
            }
        }
    }

    public boolean isAllowedByModelToolName(String modelToolName, List<String> allowedToolKeys) {
        if (allowedToolKeys == null || allowedToolKeys.isEmpty()) {
            return false;
        }
        ToolIdentity identity = identitiesByModelToolName.get(modelToolName);
        return identity != null && identity.enabled() && allowedToolKeys.contains(identity.toolKey());
    }

    public List<ToolIdentity> listToolIdentities() {
        return identitiesByToolKey.values().stream().toList();
    }

    public ToolIdentity identityByToolKey(String toolKey) {
        ToolIdentity identity = identitiesByToolKey.get(toolKey);
        if (identity == null) {
            throw new ToolNotFoundException("Unknown toolKey: " + toolKey);
        }
        return identity;
    }

    public ToolIdentity identityByModelToolName(String modelToolName) {
        ToolIdentity identity = identitiesByModelToolName.get(modelToolName);
        if (identity == null) {
            throw new ToolNotFoundException("Unknown modelToolName: " + modelToolName);
        }
        return identity;
    }

    public ToolIdentity identityByModelToolNameOrNull(String modelToolName) {
        return identitiesByModelToolName.get(modelToolName);
    }

    public ToolCallback callbackByToolKey(String toolKey) {
        ToolCallback callback = callbacksByToolKey.get(toolKey);
        if (callback == null) {
            throw new ToolNotFoundException("Unknown toolKey: " + toolKey);
        }
        return callback;
    }
}
