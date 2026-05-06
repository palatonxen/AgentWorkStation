package com.example.minilynxe.integration;

import com.example.minilynxe.llm.RealToolCallingRequest;
import com.example.minilynxe.llm.RealToolCallingResult;
import com.example.minilynxe.llm.RealToolCallingService;
import com.example.minilynxe.recorder.ToolCallRecordRepository;
import com.example.minilynxe.tool.CalculatorTools;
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
