package com.example.minilynxe.llm;

import java.util.List;

public record RealToolCallingRequest(
        String expression,
        String model,
        List<String> allowedToolKeys,
        Integer maxToolRounds
) {
}
