package com.example.agentworkstation.integration;

import com.example.agentworkstation.recorder.AgentRun;
import com.example.agentworkstation.recorder.RunStatus;
import com.example.agentworkstation.recorder.dto.ToolCallRecordResponse;
import com.example.agentworkstation.template.FuncAgentTemplate;
import com.example.agentworkstation.template.ToolChoicePolicy;
import com.example.agentworkstation.tool.TerminateTools;
import com.example.agentworkstation.tooling.FuncAgentToolCallback;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RealFuncAgentToolIT extends RealAgentIntegrationTestBase {

    @Test
    void parentAgentCallsPublishedChildFuncAgentTool() throws Exception {
        String childFinalResult = "child-func-agent-final-result";
        var child = publishTemplate(
                uniqueServiceGroup("child"),
                "calcAnalysis",
                childTerminateTemplate(childFinalResult)
        );
        var parent = publishTemplate(
                uniqueServiceGroup("parent"),
                "parentReporter",
                parentTemplate(child.serviceGroup(), child.toolName())
        );

        JsonNode response = executeSync(
                parent.serviceGroup(),
                parent.toolName(),
                "Call the child Func-Agent and report its final result.",
                Map.of()
        );

        assertThat(response.get("status").asText()).isEqualTo("COMPLETED");

        var detail = detail(response.get("runId").asText());
        ToolCallRecordResponse parentToolCall = detail.toolCalls().stream()
                .filter(toolCall -> FuncAgentToolCallback.TOOL_KEY.equals(toolCall.toolKey()))
                .findFirst()
                .orElseThrow();
        assertThat(parentToolCall.childRunId()).isNotBlank();
        assertThat(detail.childRuns()).isNotEmpty();

        AgentRun parentRun = agentRunRepository.findById(response.get("runId").asText()).orElseThrow();
        AgentRun childRun = agentRunRepository.findById(parentToolCall.childRunId()).orElseThrow();
        assertThat(childRun.getStatus()).isEqualTo(RunStatus.COMPLETED);
        assertThat(childRun.getFinalResult()).contains(childFinalResult);
        assertThat(childRun.getRootRunId()).isEqualTo(parentRun.getRootRunId());
        assertThat(childRun.getParentRunId()).isEqualTo(parentRun.getCurrentRunId());
        assertThat(childRun.getCurrentRunId()).isEqualTo(childRun.getId());
        assertThat(childRun.getRunDepth()).isEqualTo(parentRun.getRunDepth() + 1);
        assertThat(childRun.getToolCallId()).isEqualTo(parentToolCall.id());
    }

    private FuncAgentTemplate childTerminateTemplate(String finalResult) {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Real Child Func Agent " + UUID.randomUUID());
        template.setDescription("Child Func-Agent returns a fixed final result through terminateTool");
        template.setOutputSpec("Child final result");
        template.setMaxStepsPerAgent(1);
        template.addStep(step(
                1,
                "Child Finalizer",
                """
                        You must immediately call terminateTool with finalAnswer exactly %s.
                        Use native tool calling.
                        Do not answer directly.
                        """.formatted(finalResult),
                List.of(TerminateTools.TOOL_KEY),
                List.of(TerminateTools.TOOL_KEY),
                ToolChoicePolicy.TERMINATE_REQUIRED
        ));
        return template;
    }

    private FuncAgentTemplate parentTemplate(String childServiceGroup, String childToolName) {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Real Parent Func Agent " + UUID.randomUUID());
        template.setDescription("Parent Func-Agent calls a published child Func-Agent");
        template.setOutputSpec("Parent final report");
        template.setMaxStepsPerAgent(1);
        template.addStep(step(
                1,
                "Parent Child Caller",
                """
                        You must call callFuncAgentTool using a native tool call.
                        Use serviceGroup %s and toolName %s.
                        Set input to: Return the child final result.
                        Set inputParams to an empty object.
                        After the tool returns, answer by copying the child finalResult.
                        Do not answer directly before calling the tool.
                        """.formatted(childServiceGroup, childToolName),
                List.of(FuncAgentToolCallback.TOOL_KEY),
                List.of(FuncAgentToolCallback.TOOL_KEY),
                ToolChoicePolicy.REQUIRED_ALL
        ));
        return template;
    }
}
