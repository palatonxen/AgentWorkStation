package com.example.minilynxe.tool;

import com.example.minilynxe.exception.ToolNotFoundException;
import com.example.minilynxe.tooling.FuncAgentToolCallback;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ToolRegistry {

    private final Map<String, RegisteredTool> tools = new LinkedHashMap<>();

    public ToolRegistry(
            ObservationTools observationTools,
            MarkdownTools markdownTools,
            JsonTools jsonTools,
            CalculatorTools calculatorTools,
            TerminateTools terminateTools,
            MockMcpTools mockMcpTools,
            FuncAgentToolCallback funcAgentToolCallback
    ) {
        register(ObservationTools.TOOL_KEY, "builtin", "observationTool",
                "Record a visible observation for the current agent step.", false, true, observationTools);
        register(MarkdownTools.TOOL_KEY, "builtin", "markdownTool",
                "Format a title and body as a small Markdown document.", false, true, markdownTools);
        register(JsonTools.TOOL_KEY, "builtin", "extractJsonTool",
                "Extract the first valid JSON object or array from text.", false, true, jsonTools);
        register(CalculatorTools.TOOL_KEY, "builtin", "calculatorTool",
                "Calculate a safe arithmetic expression with +, -, *, / and parentheses.", false, true, calculatorTools);
        register(TerminateTools.TOOL_KEY, "builtin", "terminateTool",
                "Return the final answer and mark the workflow as ready to terminate.", true, true, terminateTools);
        register(MockMcpTools.TOOL_KEY, "mockMcp", "searchTool",
                "Return a deterministic mock search result for learning and tests.", false, true, mockMcpTools);
        register(FuncAgentToolCallback.TOOL_KEY, "builtin", "callFuncAgentTool",
                "Call a published Func-Agent by serviceGroup and toolName.", false, true, funcAgentToolCallback);
    }

    /**
     * Legacy bean-array resolver used before Spring AI ToolCallback registration.
     * New runtime code must use MiniToolCallbackRegistry.
     */
    @Deprecated(since = "0.3.0", forRemoval = true)
    public Object[] resolveTools(List<String> allowedToolKeys) {
        validateAllowedToolKeys(allowedToolKeys);
        if (allowedToolKeys == null || allowedToolKeys.isEmpty()) {
            return new Object[0];
        }

        List<Object> resolved = new ArrayList<>();
        for (String toolKey : allowedToolKeys) {
            RegisteredTool tool = tools.get(toolKey);
            if (tool != null && tool.descriptor().enabled()) {
                resolved.add(tool.bean());
            }
        }
        return resolved.toArray();
    }

    public List<ToolDescriptor> listTools() {
        return tools.values().stream()
                .map(RegisteredTool::descriptor)
                .toList();
    }

    public boolean exists(String toolKey) {
        return tools.containsKey(toolKey);
    }

    public ToolDescriptor getDescriptor(String toolKey) {
        RegisteredTool tool = tools.get(toolKey);
        if (tool == null) {
            throw new ToolNotFoundException("Unknown toolKey: " + toolKey);
        }
        return tool.descriptor();
    }

    public void validateAllowedToolKeys(List<String> allowedToolKeys) {
        if (allowedToolKeys == null) {
            return;
        }
        for (String toolKey : allowedToolKeys) {
            if (!exists(toolKey)) {
                throw new ToolNotFoundException("Unknown toolKey: " + toolKey);
            }
        }
    }

    public boolean isAllowed(String toolKey, List<String> allowedToolKeys) {
        return exists(toolKey) && allowedToolKeys != null && allowedToolKeys.contains(toolKey);
    }

    private void register(
            String toolKey,
            String serviceGroup,
            String toolName,
            String description,
            boolean terminable,
            boolean enabled,
            Object bean
    ) {
        tools.put(toolKey, new RegisteredTool(
                new ToolDescriptor(toolKey, serviceGroup, toolName, description, terminable, enabled),
                bean
        ));
    }

    private record RegisteredTool(ToolDescriptor descriptor, Object bean) {
    }
}
