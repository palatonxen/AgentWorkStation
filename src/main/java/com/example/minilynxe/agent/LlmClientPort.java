package com.example.minilynxe.agent;

import java.util.List;

/**
 * Legacy adapter used by the pre-Graph MiniDynamicAgent loop.
 * Retained only until the Spring AI Alibaba Graph runtime replaces this path.
 */
@Deprecated(since = "0.2.0", forRemoval = true)
public interface LlmClientPort {

    LlmClientResponse call(List<MiniAgentMessage> messages);
}
