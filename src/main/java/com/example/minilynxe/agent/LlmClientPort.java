package com.example.minilynxe.agent;

import java.util.List;

public interface LlmClientPort {

    LlmClientResponse call(List<MiniAgentMessage> messages);
}
