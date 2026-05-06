package com.example.minilynxe.integration;

import com.example.minilynxe.recorder.RunStatus;
import com.example.minilynxe.recorder.dto.ToolCallRecordResponse;
import com.example.minilynxe.template.FuncAgentTemplate;
import com.example.minilynxe.template.ToolChoicePolicy;
import com.example.minilynxe.tool.CalculatorTools;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ToolPolicyIT extends RealAgentIntegrationTestBase {

    @Test
    void requiredAllPolicyRequiresCalculatorToolCall() throws Exception {
        var published = publishTemplate(uniqueServiceGroup("policy"), "requiredCalc", calculatorTemplate());

        JsonNode response = executeSync(
                published.serviceGroup(),
                published.toolName(),
                "Calculate exactly 3 * 9 using the required calculator tool.",
                Map.of("expression", "3 * 9")
        );

        assertThat(response.get("status").asText()).isEqualTo("COMPLETED");
        var detail = detail(response.get("runId").asText());
        assertThat(detail.toolCalls())
                .extracting(ToolCallRecordResponse::toolKey)
                .contains(CalculatorTools.TOOL_KEY);
        assertThat(detail.steps()).allSatisfy(step -> assertThat(step.status()).isEqualTo(RunStatus.COMPLETED));
    }

    @Test
    void forbiddenPolicyCompletesWithoutToolCalls() throws Exception {
        var published = publishTemplate(uniqueServiceGroup("policy"), "forbiddenDirect", forbiddenTemplate());

        JsonNode response = executeSync(
                published.serviceGroup(),
                published.toolName(),
                "Answer directly with exactly direct-forbidden-answer.",
                Map.of()
        );

        assertThat(response.get("status").asText()).isEqualTo("COMPLETED");
        var detail = detail(response.get("runId").asText());
        assertThat(detail.toolCalls()).isEmpty();
        assertThat(detail.finalResult()).isNotBlank();
        assertThat(detail.steps()).hasSize(1);
        assertThat(detail.steps().get(0).status()).isEqualTo(RunStatus.COMPLETED);
    }

    private FuncAgentTemplate calculatorTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Tool Policy Required Calculator " + UUID.randomUUID());
        template.setDescription("REQUIRED_ALL calculator policy template");
        template.setOutputSpec("Final numeric answer");
        template.setMaxStepsPerAgent(1);
        template.addStep(step(
                1,
                "Required Calculator Agent",
                """
                        You must call calculatorTool for arithmetic.
                        Calculate the expression from inputParams.expression using calculatorTool before answering.
                        Use a native tool call. Do not write a JSON toolCall in your message.
                        """,
                List.of(CalculatorTools.TOOL_KEY),
                List.of(CalculatorTools.TOOL_KEY),
                ToolChoicePolicy.REQUIRED_ALL
        ));
        return template;
    }

    private FuncAgentTemplate forbiddenTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Tool Policy Forbidden " + UUID.randomUUID());
        template.setDescription("FORBIDDEN tool policy template");
        template.setOutputSpec("Direct answer");
        template.setMaxStepsPerAgent(1);
        template.addStep(step(
                1,
                "Direct Answer Agent",
                """
                        Do not call any tools.
                        Answer directly with exactly: direct-forbidden-answer
                        """,
                List.of(),
                List.of(),
                ToolChoicePolicy.FORBIDDEN
        ));
        return template;
    }
}
