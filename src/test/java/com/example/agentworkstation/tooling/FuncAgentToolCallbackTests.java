package com.example.agentworkstation.tooling;

import com.example.agentworkstation.executor.ChildRunSubmissionService;
import com.example.agentworkstation.executor.GraphRunExecutor;
import com.example.agentworkstation.recorder.AgentRun;
import com.example.agentworkstation.recorder.ExecutionRecorder;
import com.example.agentworkstation.recorder.RunStatus;
import com.example.agentworkstation.runtime.AgentExecutionContext;
import com.example.agentworkstation.tool.ToolContextKeys;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FuncAgentToolCallbackTests {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void callsChildFuncAgentAndReturnsCompletedChildRunResult() throws Exception {
        ChildRunSubmissionService childRunSubmissionService = mock(ChildRunSubmissionService.class);
        GraphRunExecutor graphRunExecutor = mock(GraphRunExecutor.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<GraphRunExecutor> graphRunExecutorProvider = mock(ObjectProvider.class);
        ExecutionRecorder executionRecorder = mock(ExecutionRecorder.class);
        AgentRun submittedChildRun = run("child-run-1", RunStatus.PENDING, null, null);
        AgentRun completedChildRun = run("child-run-1", RunStatus.COMPLETED, "child final result", null);
        when(childRunSubmissionService.submit(any(AgentExecutionContext.class), any(FuncAgentToolInput.class), eq("tool-call-1")))
                .thenReturn(submittedChildRun);
        when(graphRunExecutorProvider.getObject()).thenReturn(graphRunExecutor);
        when(graphRunExecutor.execute("child-run-1")).thenReturn(completedChildRun);

        FuncAgentToolCallback callback = new FuncAgentToolCallback(
                childRunSubmissionService,
                graphRunExecutorProvider,
                executionRecorder,
                objectMapper
        );

        String result = callback.call(
                """
                        {
                          "serviceGroup": "math",
                          "toolName": "calcAnalysis",
                          "input": "calculate",
                          "inputParams": {"expression": "1 + 2"}
                        }
                        """,
                new ToolContext(Map.of(
                        ToolContextKeys.RUN_ID, "parent-run-1",
                        ToolContextKeys.ROOT_RUN_ID, "root-run-1",
                        ToolContextKeys.CURRENT_RUN_ID, "parent-run-1",
                        ToolContextKeys.RUN_DEPTH, "0",
                        ToolContextKeys.TOOL_CALL_RECORD_ID, "tool-call-1"
                ))
        );

        JsonNode json = objectMapper.readTree(result);
        assertThat(json.get("childRunId").asText()).isEqualTo("child-run-1");
        assertThat(json.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(json.get("finalResult").asText()).isEqualTo("child final result");
        verify(executionRecorder).attachChildRun("tool-call-1", "child-run-1");
        verify(graphRunExecutor).execute("child-run-1");
    }

    private AgentRun run(String id, RunStatus status, String finalResult, String errorMessage) {
        AgentRun run = new AgentRun();
        run.setId(id);
        run.setStatus(status);
        run.setFinalResult(finalResult);
        run.setErrorMessage(errorMessage);
        return run;
    }
}
