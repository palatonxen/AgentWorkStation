package com.example.agentworkstation.tooling;

import com.example.agentworkstation.recorder.ExecutionRecorder;
import com.example.agentworkstation.recorder.ToolCallRecord;
import com.example.agentworkstation.tool.ToolContextKeys;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RecordingToolCallbackTests {

    @Test
    void toolFailureIsWrittenToToolCallRecord() {
        ExecutionRecorder executionRecorder = mock(ExecutionRecorder.class);
        ToolCallback delegate = mock(ToolCallback.class);
        ToolCallRecord record = new ToolCallRecord();
        ToolIdentity identity = new ToolIdentity(
                "builtin.testTool",
                "testTool",
                "builtin",
                "testTool",
                "test tool",
                false,
                true
        );
        when(executionRecorder.startToolCall(
                anyString(),
                anyString(),
                any(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                any()
        )).thenReturn(record);
        when(delegate.call(anyString(), any(ToolContext.class))).thenThrow(new IllegalStateException("tool exploded"));

        RecordingToolCallback callback = new RecordingToolCallback(
                identity,
                delegate,
                executionRecorder,
                new ObjectMapper()
        );

        assertThatThrownBy(() -> callback.call(
                "{\"value\":1}",
                new ToolContext(Map.of(
                        ToolContextKeys.RUN_ID, "run-1",
                        ToolContextKeys.STEP_RUN_ID, "step-1"
                ))
        )).isInstanceOf(IllegalStateException.class);

        verify(executionRecorder).failToolCall(record, "tool exploded");
    }
}
