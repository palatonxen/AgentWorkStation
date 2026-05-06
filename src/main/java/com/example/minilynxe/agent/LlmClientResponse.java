package com.example.minilynxe.agent;

import java.util.List;

/**
 * Legacy response contract for the deprecated text-protocol agent loop.
 * Graph runtime code must use Spring AI model/tool abstractions instead.
 */
@Deprecated(since = "0.2.0", forRemoval = true)
public record LlmClientResponse(
        String content,
        List<ToolCallRequest> toolCalls
) {

    public static LlmClientResponse text(String content) {
        return new LlmClientResponse(content, List.of());
    }

    public static LlmClientResponse toolCall(ToolCallRequest toolCall) {
        return new LlmClientResponse(null, List.of(toolCall));
    }

    public boolean hasToolCalls() {
        return toolCalls != null && !toolCalls.isEmpty();
    }
}
