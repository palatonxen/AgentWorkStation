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

class RealExecutorSyncIT extends RealAgentIntegrationTestBase {

    @Test
    void syncEndpointExecutesPublishedAgentThroughGraphRuntime() throws Exception {
        var published = publishTemplate(uniqueServiceGroup("sync"), "calcTool", calculatorTemplate());

        JsonNode response = executeSync(
                published.serviceGroup(),
                published.toolName(),
                "Calculate exactly (12 + 8) * 3 / 5 before answering.",
                Map.of("expression", "(12 + 8) * 3 / 5")
        );

        assertThat(response.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(response.get("finalResult").asText()).isNotBlank();

        var detail = detail(response.get("runId").asText());
        assertThat(detail.status()).isEqualTo(RunStatus.COMPLETED);
        assertThat(detail.finalResult()).isNotBlank();
        assertThat(detail.toolCalls())
                .extracting(ToolCallRecordResponse::toolKey)
                .contains(CalculatorTools.TOOL_KEY);
    }

    private FuncAgentTemplate calculatorTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Real Sync Executor Template " + UUID.randomUUID());
        template.setDescription("Sync executor real calculator template");
        template.setOutputSpec("Final numeric answer");
        template.setMaxStepsPerAgent(1);
        template.addStep(step(
                1,
                "Sync Calculator Agent",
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
