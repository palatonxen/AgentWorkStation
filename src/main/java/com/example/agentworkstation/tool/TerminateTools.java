package com.example.agentworkstation.tool;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class TerminateTools {

    public static final String TOOL_KEY = "builtin.terminateTool";

    @Tool(name = "terminateTool", description = "Return the final answer and mark the workflow as ready to terminate.")
    public String terminateTool(String finalAnswer, ToolContext toolContext) {
        if (!StringUtils.hasText(finalAnswer)) {
            throw new IllegalArgumentException("finalAnswer is required for terminateTool");
        }
        return finalAnswer.trim();
    }

    public String terminateTool(String finalAnswer) {
        return terminateTool(finalAnswer, null);
    }
}
