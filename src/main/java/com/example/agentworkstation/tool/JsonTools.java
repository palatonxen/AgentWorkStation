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

        for (int index = 0; index < text.length(); index++) {
            char current = text.charAt(index);
            if (current != '{' && current != '[') {
                continue;
            }
            String candidate = jsonCandidateFrom(text, index);
            if (candidate == null) {
                continue;
            }
            try {
                JsonNode node = objectMapper.readTree(candidate);
                return objectMapper.writeValueAsString(node);
            } catch (Exception exception) {
                // Keep scanning: the contract is to return the first valid JSON value in the text.
            }
        }
        return "{}";
    }

    private String jsonCandidateFrom(String text, int start) {
        java.util.ArrayDeque<Character> expectedClosers = new java.util.ArrayDeque<>();
        expectedClosers.push(closingFor(text.charAt(start)));
        boolean inString = false;
        boolean escaped = false;
        for (int index = start + 1; index < text.length(); index++) {
            char current = text.charAt(index);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (current == '\\') {
                    escaped = true;
                } else if (current == '"') {
                    inString = false;
                }
                continue;
            }
            if (current == '"') {
                inString = true;
                continue;
            }
            if (current == '{' || current == '[') {
                expectedClosers.push(closingFor(current));
                continue;
            }
            if (current == '}' || current == ']') {
                if (expectedClosers.isEmpty() || current != expectedClosers.pop()) {
                    return null;
                }
                if (expectedClosers.isEmpty()) {
                    return text.substring(start, index + 1);
                }
            }
        }
        return null;
    }

    private char closingFor(char open) {
        return open == '{' ? '}' : ']';
    }
}
