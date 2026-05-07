package com.example.agentworkstation.recorder;

public record RunRecordContext(
        String rootRunId,
        String parentRunId,
        String currentRunId,
        Integer runDepth,
        String userInput,
        String inputParamsJson,
        String agentInput
) {

    public static RunRecordContext root(String userInput, String inputParamsJson) {
        return new RunRecordContext(null, null, null, 0, userInput, inputParamsJson, userInput);
    }
}
