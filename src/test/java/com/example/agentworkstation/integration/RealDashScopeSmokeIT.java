package com.example.agentworkstation.integration;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class RealDashScopeSmokeIT extends RealAgentIntegrationTestBase {

    @Autowired
    private ChatClient chatClient;

    @Test
    void realModelReturnsNonEmptyText() {
        String content = chatClient.prompt()
                .user("Reply with one short English word.")
                .call()
                .content();

        assertThat(content).isNotBlank();
    }
}
