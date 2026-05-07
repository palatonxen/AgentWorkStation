package com.example.agentworkstation.integration;

import com.example.agentworkstation.llm.RealToolCallingRequest;
import com.example.agentworkstation.llm.RealToolCallingResult;
import com.example.agentworkstation.llm.RealToolCallingService;
import com.example.agentworkstation.recorder.ToolCallRecordRepository;
import com.example.agentworkstation.tool.CalculatorTools;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RealToolCallingIT extends RealAgentIntegrationTestBase {

    @Autowired
    private RealToolCallingService realToolCallingService;

    @Autowired
    private ToolCallRecordRepository toolCallRecordRepository;

    @Test
    void realModelCallsCalculatorTool() {
        RealToolCallingResult result = realToolCallingService.calculate(new RealToolCallingRequest(
                "(12 + 8) * 3 / 5",
                "qwen-plus",
                List.of(CalculatorTools.TOOL_KEY),
                4
        ));

        assertThat(result.finalText()).isNotBlank();
        assertThat(result.toolCallCount()).isGreaterThanOrEqualTo(1);
        assertThat(toolCallRecordRepository.findByRunIdOrderByCalledAtAsc(result.runId()))
                .anySatisfy(toolCall -> {
                    assertThat(toolCall.getToolKey()).isEqualTo(CalculatorTools.TOOL_KEY);
                    assertThat(toolCall.getResultJson()).contains("12");
                });
    }
}
