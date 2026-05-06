package com.example.minilynxe.tooling;

import com.example.minilynxe.exception.ToolNotFoundException;
import com.example.minilynxe.tool.CalculatorTools;
import com.example.minilynxe.tool.JsonTools;
import com.example.minilynxe.tool.MarkdownTools;
import com.example.minilynxe.tool.MockMcpTools;
import com.example.minilynxe.tool.ObservationTools;
import com.example.minilynxe.tool.TerminateTools;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class ToolKeyMapper {

    private final Map<String, String> modelToolNamesByToolKey = new LinkedHashMap<>();
    private final Map<String, String> toolKeysByModelToolName = new LinkedHashMap<>();

    public ToolKeyMapper() {
        register(ObservationTools.TOOL_KEY, "observationTool");
        register(MarkdownTools.TOOL_KEY, "markdownTool");
        register(JsonTools.TOOL_KEY, "extractJsonTool");
        register(CalculatorTools.TOOL_KEY, "calculatorTool");
        register(TerminateTools.TOOL_KEY, "terminateTool");
        register(MockMcpTools.TOOL_KEY, "mockMcp_searchTool");
        register(FuncAgentToolCallback.TOOL_KEY, FuncAgentToolCallback.MODEL_TOOL_NAME);
    }

    public String toModelToolName(String toolKey) {
        String modelToolName = modelToolNamesByToolKey.get(toolKey);
        if (modelToolName == null) {
            throw new ToolNotFoundException("Unknown toolKey: " + toolKey);
        }
        return modelToolName;
    }

    public String toToolKey(String modelToolName) {
        String toolKey = toolKeysByModelToolName.get(modelToolName);
        if (toolKey == null) {
            throw new ToolNotFoundException("Unknown modelToolName: " + modelToolName);
        }
        return toolKey;
    }

    private void register(String toolKey, String modelToolName) {
        if (!modelToolName.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalArgumentException("Invalid model tool name: " + modelToolName);
        }
        modelToolNamesByToolKey.put(toolKey, modelToolName);
        toolKeysByModelToolName.put(modelToolName, toolKey);
    }
}
