package com.example.minilynxe.executor;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@Deprecated(forRemoval = false)
public class AsyncRunExecutor {

    private final SyncRunExecutor syncRunExecutor;

    public AsyncRunExecutor(SyncRunExecutor syncRunExecutor) {
        this.syncRunExecutor = syncRunExecutor;
    }

    @Async("miniLynxeExecutor")
    public void execute(String runId) {
        syncRunExecutor.execute(runId);
    }
}
