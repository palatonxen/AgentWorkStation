package com.example.agentworkstation.tooling;

import com.example.agentworkstation.exception.ToolNotFoundException;
import com.example.agentworkstation.recorder.ExecutionRecorder;
import com.example.agentworkstation.recorder.ToolCallRecord;
import com.example.agentworkstation.recorder.ToolCallRecordRepository;
import com.example.agentworkstation.tool.CalculatorTools;
import com.example.agentworkstation.tool.JsonTools;
import com.example.agentworkstation.tool.MarkdownTools;
import com.example.agentworkstation.tool.ObservationTools;
import com.example.agentworkstation.tool.TerminateTools;
import com.example.agentworkstation.tool.ToolContextKeys;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class AgentToolCallbackRegistryTests {

    @Autowired
    private AgentToolCallbackRegistry registry;

    @Autowired
    private ExecutionRecorder executionRecorder;

    @Autowired
    private ToolCallRecordRepository toolCallRecordRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void calculatorToolCallbackCanBeCalledDirectly() {
        ToolCallback callback = registry.callbackByToolKey(CalculatorTools.TOOL_KEY);

        String result = callback.call("{\"expression\":\"1 + 2 * 3\"}");

        assertThat(callback.getToolDefinition().name()).isEqualTo("calculatorTool");
        assertThat(result).isEqualTo("7");
    }

    @Test
    void simpleBuiltInToolCallbacksCanBeCalledDirectly() throws Exception {
        assertThat(toolResult(registry.callbackByToolKey(ObservationTools.TOOL_KEY)
                .call("{\"observation\":\"  visible fact  \"}")))
                .isEqualTo("visible fact");
        assertThat(toolResult(registry.callbackByToolKey(MarkdownTools.TOOL_KEY)
                .call("{\"title\":\"Report\",\"content\":\"Done\"}")))
                .isEqualTo("# Report\n\nDone");
        assertThat(toolResult(registry.callbackByToolKey(JsonTools.TOOL_KEY)
                .call("{\"text\":\"bad {nope} then [1,2]\"}")))
                .isEqualTo("[1,2]");
        assertThat(toolResult(registry.callbackByToolKey(TerminateTools.TOOL_KEY)
                .call("{\"finalAnswer\":\"  completed  \"}")))
                .isEqualTo("completed");
    }

    private String toolResult(String rawResult) throws Exception {
        if (rawResult != null && rawResult.startsWith("\"")) {
            return objectMapper.readValue(rawResult, String.class);
        }
        return rawResult;
    }

    @Test
    void resolveCallbacksReturnsOnlyAllowedTools() {
        ToolCallback[] callbacks = registry.resolveCallbacks(List.of(CalculatorTools.TOOL_KEY));

        assertThat(callbacks).hasSize(1);
        assertThat(callbacks[0].getToolDefinition().name()).isEqualTo("calculatorTool");
    }

    @Test
    void unknownToolKeyFailsValidation() {
        assertThatThrownBy(() -> registry.resolveCallbacks(List.of("builtin.unknownTool")))
                .isInstanceOf(ToolNotFoundException.class)
                .hasMessageContaining("Unknown toolKey");
    }

    @Test
    void recordingToolCallbackWritesToolCallRecord() {
        String runId = UUID.randomUUID().toString();
        ToolIdentity identity = registry.identityByToolKey(CalculatorTools.TOOL_KEY);
        ToolCallback callback = new RecordingToolCallback(
                identity,
                registry.callbackByToolKey(CalculatorTools.TOOL_KEY),
                executionRecorder,
                objectMapper
        );

        String result = callback.call(
                "{\"expression\":\"2 + 5\"}",
                new ToolContext(Map.of(
                        ToolContextKeys.RUN_ID, runId,
                        ToolContextKeys.STEP_RUN_ID, UUID.randomUUID().toString(),
                        ToolContextKeys.THINK_ACT_RECORD_ID, UUID.randomUUID().toString()
                ))
        );

        List<ToolCallRecord> records = toolCallRecordRepository.findByRunIdOrderByCalledAtAsc(runId);
        assertThat(result).isEqualTo("7");
        assertThat(records).hasSize(1);
        assertThat(records.get(0).getToolKey()).isEqualTo(CalculatorTools.TOOL_KEY);
        assertThat(records.get(0).getServiceGroup()).isEqualTo("builtin");
        assertThat(records.get(0).getToolName()).isEqualTo("calculatorTool");
        assertThat(records.get(0).getArgumentsJson()).contains("2 + 5");
        assertThat(records.get(0).getResultJson()).contains("\"result\":\"7\"");
        assertThat(records.get(0).getErrorMessage()).isNull();
        assertThat(records.get(0).getFinishedAt()).isNotNull();
    }
}
