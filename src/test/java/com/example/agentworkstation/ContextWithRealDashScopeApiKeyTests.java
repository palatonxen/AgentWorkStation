package com.example.agentworkstation;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ContextWithRealDashScopeApiKeyTests {

    @Autowired(required = false)
    private ChatModel chatModel;

    @Autowired(required = false)
    private ChatClient chatClient;

    @Test
    void createsChatClientWhenRealApiKeyIsConfiguredWithoutCallingModel() {
        assertThat(chatModel).isNotNull();
        assertThat(chatClient).isNotNull();
    }
}
