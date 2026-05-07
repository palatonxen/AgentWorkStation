package com.example.agentworkstation.tooling;

import java.util.LinkedHashMap;
import java.util.Map;

public record FuncAgentToolInput(
        String serviceGroup,
        String toolName,
        String input,
        Map<String, Object> inputParams
) {

    public FuncAgentToolInput {
        inputParams = inputParams == null ? Map.of() : new LinkedHashMap<>(inputParams);
    }
}
