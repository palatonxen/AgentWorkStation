package com.example.minilynxe.ai;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RealDashScopeChatModelSmokeTests {

    @Autowired
    private ChatClient chatClient;

    @Test
    void qwenPlusReturnsNonEmptyText() {
        String content = chatClient.prompt()
                .user("Reply with one short English word.")
                .call()
                .content();

        assertThat(content).isNotBlank();
    }
}
