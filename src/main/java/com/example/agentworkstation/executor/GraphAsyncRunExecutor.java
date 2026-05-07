package com.example.agentworkstation.executor;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class GraphAsyncRunExecutor {

    private final GraphRunExecutor graphRunExecutor;

    public GraphAsyncRunExecutor(GraphRunExecutor graphRunExecutor) {
        this.graphRunExecutor = graphRunExecutor;
    }

    @Async("agentWorkStationExecutor")
    public void execute(String runId) {
        try {
            graphRunExecutor.execute(runId);
        } catch (RuntimeException exception) {
            graphRunExecutor.failRun(runId, exception.getMessage());
            throw exception;
        }
    }
}
