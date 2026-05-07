package com.example.agentworkstation.integration;

import com.example.agentworkstation.recorder.RunStatus;
import com.example.agentworkstation.recorder.dto.ToolCallRecordResponse;
import com.example.agentworkstation.template.FuncAgentTemplate;
import com.example.agentworkstation.template.ToolChoicePolicy;
import com.example.agentworkstation.tool.CalculatorTools;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RealExecutorAsyncIT extends RealAgentIntegrationTestBase {

    @Test
    void asyncEndpointExecutesPublishedAgentAndDetailsReachCompleted() throws Exception {
        var published = publishTemplate(uniqueServiceGroup("async"), "calcTool", calculatorTemplate());

        JsonNode submit = submitAsync(
                published.serviceGroup(),
                published.toolName(),
                "Calculate exactly 7 * (8 + 2) before answering.",
                Map.of("expression", "7 * (8 + 2)")
        );
        JsonNode detailJson = waitForTerminalDetail(submit.get("runId").asText());

        assertThat(detailJson.get("status").asText()).isEqualTo("COMPLETED");
        var detail = detail(submit.get("runId").asText());
        assertThat(detail.status()).isEqualTo(RunStatus.COMPLETED);
        assertThat(detail.finalResult()).isNotBlank();
        assertThat(detail.toolCalls())
                .extracting(ToolCallRecordResponse::toolKey)
                .contains(CalculatorTools.TOOL_KEY);
    }

    private FuncAgentTemplate calculatorTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Real Async Executor Template " + UUID.randomUUID());
        template.setDescription("Async executor real calculator template");
        template.setOutputSpec("Final numeric answer");
        template.setMaxStepsPerAgent(1);
        template.addStep(step(
                1,
                "Async Calculator Agent",
                """
                        You must call calculatorTool for arithmetic.
                        Calculate the expression from inputParams.expression using calculatorTool before answering.
                        Use native tool calling.
                        """,
                List.of(CalculatorTools.TOOL_KEY),
                List.of(CalculatorTools.TOOL_KEY),
                ToolChoicePolicy.REQUIRED_ALL
        ));
        return template;
    }
}
