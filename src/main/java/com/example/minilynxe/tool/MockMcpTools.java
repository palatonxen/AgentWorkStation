package com.example.minilynxe.tool;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class MockMcpTools {

    public static final String TOOL_KEY = "mockMcp.searchTool";

    @Tool(name = "searchTool", description = "Return a deterministic mock search result for learning and tests.")
    public String searchTool(String query, ToolContext toolContext) {
        return searchTool(query);
    }

    public String searchTool(String query) {
        String safeQuery = query == null ? "" : query.trim();
        return "Mock search result for: " + safeQuery;
    }
}
