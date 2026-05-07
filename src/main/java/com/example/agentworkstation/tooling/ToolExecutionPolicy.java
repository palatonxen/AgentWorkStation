package com.example.agentworkstation.tooling;

import com.example.agentworkstation.exception.ToolNotAllowedException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ToolExecutionPolicy {

    private final AgentToolCallbackRegistry registry;
    private final Set<String> deniedToolKeys;

    public ToolExecutionPolicy(
            AgentToolCallbackRegistry registry,
            @Value("${agent-workstation.tools.denied-tool-keys:}") String deniedToolKeys
    ) {
        this.registry = registry;
        this.deniedToolKeys = parseDeniedToolKeys(deniedToolKeys);
    }

    public void assertAllowedToolKeys(List<String> allowedToolKeys) {
        // allowedToolKeys 是模板作者授予当前 Step 的工具边界，执行前先做存在性和禁用校验。
        registry.validateAllowedToolKeys(allowedToolKeys);
        if (allowedToolKeys == null) {
            return;
        }
        for (String toolKey : allowedToolKeys) {
            if (deniedToolKeys.contains(toolKey)) {
                throw new ToolNotAllowedException("Dangerous tool is denied: " + toolKey);
            }
        }
    }

    public void assertAllowedByModelToolName(String modelToolName, List<String> allowedToolKeys) {
        // 模型返回的是模型可见工具名，需要映射回 toolKey 后再做白名单与危险工具校验。
        if (!registry.isAllowedByModelToolName(modelToolName, allowedToolKeys)) {
            throw new ToolNotAllowedException("Tool is not allowed in current step: " + modelToolName);
        }
        ToolIdentity identity = registry.identityByModelToolName(modelToolName);
        if (deniedToolKeys.contains(identity.toolKey())) {
            throw new ToolNotAllowedException("Dangerous tool is denied: " + identity.toolKey());
        }
    }

    private Set<String> parseDeniedToolKeys(String value) {
        if (value == null || value.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(toolKey -> !toolKey.isBlank())
                .collect(Collectors.toUnmodifiableSet());
    }
}
