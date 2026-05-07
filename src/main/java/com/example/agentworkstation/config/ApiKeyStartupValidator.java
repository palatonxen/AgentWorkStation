package com.example.agentworkstation.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class ApiKeyStartupValidator implements InitializingBean {

    public static final String MISSING_API_KEY_MESSAGE =
            "AI_DASHSCOPE_API_KEY is required for real Agent runtime.";

    private final boolean requireApiKey;
    private final String dashScopeApiKey;

    public ApiKeyStartupValidator(
            @Value("${agent-workstation.llm.require-api-key:true}") boolean requireApiKey,
            @Value("${spring.ai.dashscope.api-key:}") String dashScopeApiKey
    ) {
        this.requireApiKey = requireApiKey;
        this.dashScopeApiKey = dashScopeApiKey;
    }

    @Override
    public void afterPropertiesSet() {
        if (requireApiKey && !StringUtils.hasText(dashScopeApiKey)) {
            throw new IllegalStateException(MISSING_API_KEY_MESSAGE);
        }
    }
}
