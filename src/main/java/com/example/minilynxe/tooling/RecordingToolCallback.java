package com.example.minilynxe.tooling;

import com.example.minilynxe.recorder.ExecutionRecorder;
import com.example.minilynxe.recorder.ToolCallRecord;
import com.example.minilynxe.tool.ToolContextKeys;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.Map;

public class RecordingToolCallback implements ToolCallback {

    private final ToolIdentity identity;
    private final ToolCallback delegate;
    private final ExecutionRecorder executionRecorder;
    private final ObjectMapper objectMapper;

    public RecordingToolCallback(
            ToolIdentity identity,
            ToolCallback delegate,
            ExecutionRecorder executionRecorder,
            ObjectMapper objectMapper
    ) {
        this.identity = identity;
        this.delegate = delegate;
        this.executionRecorder = executionRecorder;
        this.objectMapper = objectMapper;
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return delegate.getToolDefinition();
    }

    @Override
    public ToolMetadata getToolMetadata() {
        return delegate.getToolMetadata();
    }

    @Override
    public String call(String toolInput) {
        return call(toolInput, null);
    }

    @Override
    public String call(String toolInput, ToolContext toolContext) {
        ToolCallRecord record = executionRecorder.startToolCall(
                requiredContextValue(toolContext, ToolContextKeys.RUN_ID),
                requiredContextValue(toolContext, ToolContextKeys.STEP_RUN_ID),
                contextValue(toolContext, ToolContextKeys.THINK_ACT_RECORD_ID),
                identity.toolKey(),
                identity.modelToolName(),
                identity.serviceGroup(),
                identity.toolName(),
                toolInput,
                writeJson(toolContext == null ? Map.of() : toolContext.getContext()),
                identity.terminable()
        );
        ToolContext effectiveToolContext = withContextValue(toolContext, ToolContextKeys.TOOL_CALL_RECORD_ID, record.getId());

        try {
            String result = delegate.call(toolInput, effectiveToolContext);
            if (identity.terminable()) {
                handleTerminableResult(result, effectiveToolContext);
            }
            executionRecorder.finishToolCall(record, writeJson(Map.of("result", result == null ? "" : result)));
            return result;
        } catch (Exception exception) {
            String errorMessage = StringUtils.hasText(exception.getMessage())
                    ? exception.getMessage()
                    : "Tool call failed";
            executionRecorder.failToolCall(record, errorMessage);
            throw exception;
        }
    }

    @SuppressWarnings("unchecked")
    private void handleTerminableResult(String result, ToolContext toolContext) {
        if (!StringUtils.hasText(result)) {
            throw new IllegalArgumentException("finalAnswer is required for terminateTool");
        }
        Map<String, Object> graphSignal = null;
        if (toolContext != null && toolContext.getContext() != null) {
            Object value = toolContext.getContext().get(ToolContextKeys.GRAPH_SIGNAL);
            if (value instanceof Map<?, ?> map) {
                graphSignal = (Map<String, Object>) map;
            }
        }
        if (graphSignal == null) {
            graphSignal = new LinkedHashMap<>();
        }
        graphSignal.put("finished", true);
        graphSignal.put("finalResult", result.trim());
    }

    private String requiredContextValue(ToolContext toolContext, String key) {
        String value = contextValue(toolContext, key);
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(key + " is required in ToolContext");
        }
        return value;
    }

    private String contextValue(ToolContext toolContext, String key) {
        if (toolContext == null || toolContext.getContext() == null) {
            return null;
        }
        Object value = toolContext.getContext().get(key);
        return value == null ? null : String.valueOf(value);
    }

    private ToolContext withContextValue(ToolContext toolContext, String key, Object value) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (toolContext != null && toolContext.getContext() != null) {
            values.putAll(toolContext.getContext());
        }
        if (value != null) {
            values.put(key, value);
        }
        return new ToolContext(values);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            return "{}";
        }
    }
}
