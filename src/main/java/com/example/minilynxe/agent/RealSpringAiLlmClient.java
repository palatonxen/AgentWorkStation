package com.example.minilynxe.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Legacy plain ChatClient adapter.
 * It is retained only while the Graph runtime is being introduced and must not
 * be used as proof of native Spring AI tool calling.
 */
@Component
@Deprecated(since = "0.1.0", forRemoval = true)
public class RealSpringAiLlmClient implements LlmClientPort {

    private final ObjectProvider<ChatClient> chatClientProvider;
    private final ObjectMapper objectMapper;

    public RealSpringAiLlmClient(ObjectProvider<ChatClient> chatClientProvider, ObjectMapper objectMapper) {
        this.chatClientProvider = chatClientProvider;
        this.objectMapper = objectMapper;
    }

    @Override
    public LlmClientResponse call(List<MiniAgentMessage> messages) {
        ChatClient chatClient = chatClientProvider.getIfAvailable();
        if (chatClient == null) {
            throw new IllegalStateException(
                    "ChatClient is not available. Configure AI_DASHSCOPE_API_KEY for real Agent runtime."
            );
        }

        String prompt = messages.stream()
                .map(message -> message.role() + ":\n" + message.content())
                .reduce((left, right) -> left + "\n\n" + right)
                .orElse("");

        String content = chatClient.prompt()
                .user(prompt)
                .call()
                .content();

        return parseResponse(content);
    }

    private LlmClientResponse parseResponse(String content) {
        if (content == null || content.isBlank()) {
            return LlmClientResponse.text("");
        }

        try {
            JsonNode root = objectMapper.readTree(content);
            JsonNode toolCall = root.get("toolCall");
            if (toolCall == null) {
                return LlmClientResponse.text(root.path("content").asText(content));
            }

            String toolKey = toolCall.path("toolKey").asText(null);
            Map<String, Object> arguments = objectMapper.convertValue(
                    toolCall.path("arguments"),
                    objectMapper.getTypeFactory().constructMapType(LinkedHashMap.class, String.class, Object.class)
            );
            String actionSummary = root.path("actionSummary").asText("Call tool " + toolKey);
            return LlmClientResponse.toolCall(new ToolCallRequest(toolKey, arguments, actionSummary));
        } catch (Exception exception) {
            return LlmClientResponse.text(content);
        }
    }
}
