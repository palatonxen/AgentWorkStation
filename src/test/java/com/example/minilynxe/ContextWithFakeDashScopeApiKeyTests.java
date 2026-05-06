package com.example.minilynxe;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestPropertySource(properties = "spring.ai.dashscope.api-key=fake-test-key")
class ContextWithFakeDashScopeApiKeyTests {

    @Autowired(required = false)
    private ChatModel chatModel;

    @Autowired(required = false)
    private ChatClient chatClient;

    @Test
    void createsChatClientWhenApiKeyIsConfiguredWithoutCallingModel() {
        assertThat(chatModel).isNotNull();
        assertThat(chatClient).isNotNull();
    }
}
