package com.example.agentworkstation.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Component;

@Component
public class ObservationTools {

    public static final String TOOL_KEY = "builtin.observationTool";

    @Tool(name = "observationTool", description = "Record a visible observation for the current agent step.")
    public String observationTool(String observation, ToolContext toolContext) {
        return observation == null ? "" : observation.trim();
    }

    public String observationTool(String observation) {
        return observationTool(observation, null);
    }
}
