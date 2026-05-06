package com.example.minilynxe.agent;

public record MiniAgentMessage(
        String role,
        String content
) {
}
