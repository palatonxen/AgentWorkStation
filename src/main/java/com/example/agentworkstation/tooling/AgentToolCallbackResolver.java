package com.example.agentworkstation.tooling;

import com.example.agentworkstation.recorder.ExecutionRecorder;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AgentToolCallbackResolver {

    private final AgentToolCallbackRegistry registry;
    private final ExecutionRecorder executionRecorder;
    private final ObjectMapper objectMapper;

    public AgentToolCallbackResolver(
            AgentToolCallbackRegistry registry,
            ExecutionRecorder executionRecorder,
            ObjectMapper objectMapper
    ) {
        this.registry = registry;
        this.executionRecorder = executionRecorder;
        this.objectMapper = objectMapper;
    }

    public ToolCallback[] resolveRecordingCallbacks(List<String> allowedToolKeys, ToolContext toolContext) {
        registry.validateAllowedToolKeys(allowedToolKeys);
        if (allowedToolKeys == null || allowedToolKeys.isEmpty()) {
            return new ToolCallback[0];
        }
        return allowedToolKeys.stream()
                .map(toolKey -> recordingCallback(toolKey, toolContext))
                .toArray(ToolCallback[]::new);
    }

    private ToolCallback recordingCallback(String toolKey, ToolContext toolContext) {
        ToolIdentity identity = registry.identityByToolKey(toolKey);
        ToolCallback callback = registry.callbackByToolKey(toolKey);
        return new ContextBoundRecordingToolCallback(
                new RecordingToolCallback(identity, callback, executionRecorder, objectMapper),
                toolContext
        );
    }

    private record ContextBoundRecordingToolCallback(
            RecordingToolCallback delegate,
            ToolContext toolContext
    ) implements ToolCallback {

        @Override
        public org.springframework.ai.tool.definition.ToolDefinition getToolDefinition() {
            return delegate.getToolDefinition();
        }

        @Override
        public org.springframework.ai.tool.metadata.ToolMetadata getToolMetadata() {
            return delegate.getToolMetadata();
        }

        @Override
        public String call(String toolInput) {
            return delegate.call(toolInput, toolContext);
        }

        @Override
        public String call(String toolInput, ToolContext overrideContext) {
            return delegate.call(toolInput, overrideContext == null ? toolContext : overrideContext);
        }
    }
}
