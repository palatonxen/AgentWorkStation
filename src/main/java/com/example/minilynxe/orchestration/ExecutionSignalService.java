package com.example.minilynxe.orchestration;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ExecutionSignalService {

    private final Map<String, String> finalResults = new ConcurrentHashMap<>();

    public void markFinished(String runId, String finalAnswer) {
        if (runId != null) {
            finalResults.put(runId, finalAnswer);
        }
    }

    public String getFinalResult(String runId) {
        return runId == null ? null : finalResults.get(runId);
    }

    public void clear(String runId) {
        if (runId != null) {
            finalResults.remove(runId);
        }
    }
}
