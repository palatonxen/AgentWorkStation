package com.example.minilynxe.integration;

import com.example.minilynxe.recorder.RunStatus;
import com.example.minilynxe.recorder.dto.ToolCallRecordResponse;
import com.example.minilynxe.template.FuncAgentTemplate;
import com.example.minilynxe.template.ToolChoicePolicy;
import com.example.minilynxe.tool.TerminateTools;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RealTerminateIT extends RealAgentIntegrationTestBase {

    @Test
    void terminateToolCompletesRunEarlyAndSkipsLaterStep() throws Exception {
        var published = publishTemplate(uniqueServiceGroup("term"), "terminateTool", terminateTemplate());

        JsonNode response = executeSync(
                published.serviceGroup(),
                published.toolName(),
                "Immediately call terminateTool with finalAnswer exactly early-final-answer.",
                Map.of("finalAnswer", "early-final-answer")
        );

        assertThat(response.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(response.get("finalResult").asText()).contains("early-final-answer");

        var detail = detail(response.get("runId").asText());
        assertThat(detail.status()).isEqualTo(RunStatus.COMPLETED);
        assertThat(detail.steps()).hasSize(1);
        assertThat(detail.toolCalls())
                .anySatisfy(toolCall -> {
                    assertThat(toolCall.toolKey()).isEqualTo(TerminateTools.TOOL_KEY);
                    assertThat(toolCall.terminable()).isTrue();
                    assertThat(toolCall.status()).isEqualTo(RunStatus.COMPLETED);
                });
        assertThat(detail.toolCalls())
                .extracting(ToolCallRecordResponse::toolKey)
                .contains(TerminateTools.TOOL_KEY);
    }

    private FuncAgentTemplate terminateTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Real Terminate Template " + UUID.randomUUID());
        template.setDescription("Terminate tool real integration template");
        template.setOutputSpec("Final answer");
        template.setMaxStepsPerAgent(2);
        template.addStep(step(
                1,
                "Terminating Agent",
                """
                        You must immediately call terminateTool with finalAnswer exactly early-final-answer.
                        Use a native tool call. Do not write a JSON toolCall in your message.
                        Do not answer directly.
                        """,
                List.of(TerminateTools.TOOL_KEY),
                List.of(TerminateTools.TOOL_KEY),
                ToolChoicePolicy.TERMINATE_REQUIRED
        ));
        template.addStep(step(
                2,
                "Should Not Run",
                "This step should not run after terminateTool finishes the graph.",
                List.of(),
                List.of(),
                ToolChoicePolicy.FORBIDDEN
        ));
        return template;
    }
}
