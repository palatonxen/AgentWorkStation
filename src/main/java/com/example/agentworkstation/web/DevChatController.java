package com.example.agentworkstation.web;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/dev")
public class DevChatController {

    private final ObjectProvider<ChatClient> chatClientProvider;
    private final String dashScopeApiKey;

    public DevChatController(
            ObjectProvider<ChatClient> chatClientProvider,
            @Value("${spring.ai.dashscope.api-key:}") String dashScopeApiKey
    ) {
        this.chatClientProvider = chatClientProvider;
        this.dashScopeApiKey = dashScopeApiKey;
    }

    @GetMapping("/chat")
    public ResponseEntity<Map<String, String>> chat(@RequestParam(defaultValue = "hello") String message) {
        if (!StringUtils.hasText(dashScopeApiKey)) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of(
                            "error", "DashScope API key is not configured",
                            "message", "Set AI_DASHSCOPE_API_KEY before calling /api/dev/chat"
                    ));
        }

        ChatClient chatClient = chatClientProvider.getIfAvailable();
        if (chatClient == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of(
                            "error", "ChatClient is not available",
                            "message", "Check Spring AI Alibaba DashScope configuration"
                    ));
        }

        String content = chatClient.prompt()
                .user(message)
                .call()
                .content();

        return ResponseEntity.ok(Map.of("content", content == null ? "" : content));
    }
}
