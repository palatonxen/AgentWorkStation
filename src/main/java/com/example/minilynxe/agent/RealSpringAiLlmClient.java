package com.example.minilynxe.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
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
            return parseResponse(fallbackMockResult(messages));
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

    private String fallbackMockResult(List<MiniAgentMessage> messages) {
        String prompt = messages.stream()
                .map(MiniAgentMessage::content)
                .reduce((left, right) -> left + "\n" + right)
                .orElse("");
        String stepOrder = extractLineValue(prompt, "当前步骤序号：");
        String agentName = extractLineValue(prompt, "当前 Agent 名称：");
        String allowedTools = extractLineValue(prompt, "当前步骤可用工具：");
        if (!prompt.contains("observation:")) {
            String toolCall = fallbackToolCall(prompt, stepOrder, agentName, allowedTools);
            if (toolCall != null) {
                return toolCall;
            }
        }
        if (!stepOrder.isBlank() && !agentName.isBlank()) {
            return "Mock result for step " + stepOrder + ": " + agentName;
        }
        return "Mock result: ChatClient is not configured.";
    }

    private String fallbackToolCall(String prompt, String stepOrder, String agentName, String allowedTools) {
        if (allowedTools.contains("builtin.terminateTool")) {
            return """
                    {"toolCall":{"toolKey":"builtin.terminateTool","arguments":{"finalAnswer":"Mock result for step %s: %s (final)"}},"actionSummary":"Finish workflow with mock final answer"}
                    """.formatted(escapeJson(stepOrder), escapeJson(agentName)).trim();
        }
        if (allowedTools.contains("builtin.calculatorTool")) {
            String expression = extractJsonStringValue(prompt, "expression");
            if (expression.isBlank()) {
                expression = "1 + 1";
            }
            return """
                    {"toolCall":{"toolKey":"builtin.calculatorTool","arguments":{"expression":"%s"}},"actionSummary":"Calculate expression with mock fallback"}
                    """.formatted(escapeJson(expression)).trim();
        }
        if (allowedTools.contains("builtin.markdownTool")) {
            return """
                    {"toolCall":{"toolKey":"builtin.markdownTool","arguments":{"title":"%s","content":"Mock markdown content for step %s"}},"actionSummary":"Generate mock markdown"}
                    """.formatted(escapeJson(agentName), escapeJson(stepOrder)).trim();
        }
        if (allowedTools.contains("builtin.extractJsonTool")) {
            return """
                    {"toolCall":{"toolKey":"builtin.extractJsonTool","arguments":{"text":"{\\"summary\\":\\"mock json\\"}"}},"actionSummary":"Extract mock JSON"}
                    """.trim();
        }
        if (allowedTools.contains("builtin.observationTool")) {
            return """
                    {"toolCall":{"toolKey":"builtin.observationTool","arguments":{"observation":"Mock observation for step %s: %s"}},"actionSummary":"Record mock observation"}
                    """.formatted(escapeJson(stepOrder), escapeJson(agentName)).trim();
        }
        if (allowedTools.contains("mockMcp.searchTool")) {
            return """
                    {"toolCall":{"toolKey":"mockMcp.searchTool","arguments":{"query":"mock query"}},"actionSummary":"Run mock MCP search"}
                    """.trim();
        }
        return null;
    }

    private String extractJsonStringValue(String text, String fieldName) {
        String marker = "\"" + fieldName + "\":";
        int markerIndex = text.indexOf(marker);
        if (markerIndex < 0) {
            return "";
        }
        int valueStart = text.indexOf('"', markerIndex + marker.length());
        if (valueStart < 0) {
            return "";
        }
        int valueEnd = text.indexOf('"', valueStart + 1);
        if (valueEnd < 0) {
            return "";
        }
        return text.substring(valueStart + 1, valueEnd);
    }

    private String escapeJson(String value) {
        return value == null ? "" : value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");
    }

    private String extractLineValue(String text, String prefix) {
        for (String line : text.split("\\R")) {
            if (line.startsWith(prefix)) {
                return line.substring(prefix.length()).trim();
            }
        }
        return "";
    }
}
