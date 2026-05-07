package com.example.agentworkstation.executor;

import com.example.agentworkstation.executor.dto.ExecuteToolRequest;
import com.example.agentworkstation.executor.dto.RunResultResponse;
import com.example.agentworkstation.executor.dto.RunSubmitResponse;
import com.example.agentworkstation.recorder.AgentRun;
import org.springframework.stereotype.Service;

@Service
public class ExecutorFacadeService {

    private final RunSubmissionService runSubmissionService;
    private final GraphAsyncRunExecutor graphAsyncRunExecutor;
    private final GraphRunExecutor graphRunExecutor;

    public ExecutorFacadeService(
            RunSubmissionService runSubmissionService,
            GraphAsyncRunExecutor graphAsyncRunExecutor,
            GraphRunExecutor graphRunExecutor
    ) {
        this.runSubmissionService = runSubmissionService;
        this.graphAsyncRunExecutor = graphAsyncRunExecutor;
        this.graphRunExecutor = graphRunExecutor;
    }

    public RunSubmitResponse executeByToolNameAsync(ExecuteToolRequest request) {
        AgentRun run = runSubmissionService.submit(request);
        graphAsyncRunExecutor.execute(run.getId());
        return new RunSubmitResponse(
                run.getId(),
                run.getRootRunId(),
                run.getStatus(),
                "Run submitted"
        );
    }

    public RunResultResponse executeByToolNameSync(ExecuteToolRequest request) {
        AgentRun run = runSubmissionService.submit(request);
        AgentRun completedRun = graphRunExecutor.execute(run.getId());
        return toResultResponse(completedRun);
    }

    private RunResultResponse toResultResponse(AgentRun run) {
        return new RunResultResponse(
                run.getId(),
                run.getStatus(),
                run.getFinalResult(),
                run.getErrorMessage()
        );
    }
}
