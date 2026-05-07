package com.example.agentworkstation.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class MarkdownTools {

    public static final String TOOL_KEY = "builtin.markdownTool";

    @Tool(name = "markdownTool", description = "Format a title and body as a small Markdown document.")
    public String markdownTool(String title, String content, ToolContext toolContext) {
        String safeTitle = StringUtils.hasText(title) ? title.trim() : "Result";
        String safeContent = content == null ? "" : content.trim();
        return "# " + safeTitle + "\n\n" + safeContent;
    }

    public String markdownTool(String title, String content) {
        return markdownTool(title, content, null);
    }
}
