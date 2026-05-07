package com.example.agentworkstation.tool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class JsonTools {

    public static final String TOOL_KEY = "builtin.extractJsonTool";

    private final ObjectMapper objectMapper;

    public JsonTools(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Tool(name = "extractJsonTool", description = "Extract the first valid JSON object or array from text.")
    public String extractJsonTool(String text, ToolContext toolContext) {
        return extractJsonTool(text);
    }

    public String extractJsonTool(String text) {
        if (text == null || text.isBlank()) {
            return "{}";
        }

        String trimmed = text.trim();
        String extracted = firstJsonCandidate(trimmed);
        if (extracted == null) {
            return "{}";
        }

        try {
            JsonNode node = objectMapper.readTree(extracted);
            return objectMapper.writeValueAsString(node);
        } catch (Exception exception) {
            return "{}";
        }
    }

    private String firstJsonCandidate(String text) {
        String object = between(text, '{', '}');
        String array = between(text, '[', ']');
        if (object == null) {
            return array;
        }
        if (array == null) {
            return object;
        }
        return text.indexOf(object) <= text.indexOf(array) ? object : array;
    }

    private String between(String text, char open, char close) {
        int start = text.indexOf(open);
        int end = text.lastIndexOf(close);
        if (start < 0 || end <= start) {
            return null;
        }
        return text.substring(start, end + 1);
    }
}
