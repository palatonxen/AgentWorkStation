package com.example.minilynxe.llm;

import com.example.minilynxe.recorder.ToolCallRecord;
import com.example.minilynxe.recorder.ToolCallRecordRepository;
import com.example.minilynxe.tool.CalculatorTools;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RealToolCallingServiceTests {

    @Autowired
    private RealToolCallingService realToolCallingService;

    @Autowired
    private ToolCallRecordRepository toolCallRecordRepository;

    @Test
    void realDashScopeToolCallingLoopExecutesCalculatorTool() {
        RealToolCallingResult result = realToolCallingService.calculate(new RealToolCallingRequest(
                "(12 + 8) * 3 / 5",
                "qwen-plus",
                List.of(CalculatorTools.TOOL_KEY),
                4
        ));

        List<ToolCallRecord> toolCalls = toolCallRecordRepository.findByRunIdOrderByCalledAtAsc(result.runId());

        assertThat(result.finalText()).isNotBlank();
        assertThat(toolCalls)
                .anySatisfy(toolCall -> {
                    assertThat(toolCall.getToolKey()).isEqualTo(CalculatorTools.TOOL_KEY);
                    assertThat(toolCall.getResultJson()).contains("12");
                });
        assertThat(result.toolCallCount()).isGreaterThanOrEqualTo(1);
    }
}
