package com.example.minilynxe.executor;

import com.example.minilynxe.publish.PublishedFuncAgentService;
import com.example.minilynxe.publish.dto.PublishAgentRequest;
import com.example.minilynxe.publish.dto.PublishedAgentResponse;
import com.example.minilynxe.recorder.AgentRun;
import com.example.minilynxe.recorder.AgentRunRepository;
import com.example.minilynxe.tool.CalculatorTools;
import com.example.minilynxe.tool.TerminateTools;
import com.example.minilynxe.tooling.FuncAgentToolCallback;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ExecutorControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PublishedFuncAgentService publishedFuncAgentService;

    @Autowired
    private AgentRunRepository agentRunRepository;

    @Test
    void executesPublishedAgentSynchronously() throws Exception {
        PublishedTool publishedTool = createPublishedTool("syncTool");

        String response = mockMvc.perform(post("/api/executor/executeByToolNameSync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(executeJson(
                                publishedTool.serviceGroup(),
                                publishedTool.toolName(),
                                "Immediately call terminateTool with finalAnswer exactly early-final-answer. Do not answer directly.",
                                Map.of("finalAnswer", "early-final-answer")
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.finalResult").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String runId = objectMapper.readTree(response).get("runId").asText();

        mockMvc.perform(get("/api/executor/details/{runId}", runId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(runId))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.requestSource").value("TEST"))
                .andExpect(jsonPath("$.conversationId").isNotEmpty())
                .andExpect(jsonPath("$.uploadKey").isNotEmpty())
                .andExpect(jsonPath("$.run.id").value(runId))
                .andExpect(jsonPath("$.run.status").value("COMPLETED"))
                .andExpect(jsonPath("$.run.requestSource").value("TEST"))
                .andExpect(jsonPath("$.invocationSnapshot.runId").value(runId))
                .andExpect(jsonPath("$.invocationSnapshot.requestSource").value("TEST"))
                .andExpect(jsonPath("$.invocationSnapshot.conversationId").isNotEmpty())
                .andExpect(jsonPath("$.invocationSnapshot.uploadKey").isNotEmpty())
                .andExpect(jsonPath("$.steps.length()").value(1))
                .andExpect(jsonPath("$.graphEvents.length()").value(2))
                .andExpect(jsonPath("$.modelTurns.length()").isNotEmpty())
                .andExpect(jsonPath("$.toolCalls.length()").isNotEmpty())
                .andExpect(jsonPath("$.toolCalls[0].toolKey").value(CalculatorTools.TOOL_KEY));
    }

    @Test
    void submitsPublishedAgentAsynchronouslyAndDetailsShowSteps() throws Exception {
        PublishedTool publishedTool = createPublishedTool("asyncTool");

        String response = mockMvc.perform(post("/api/executor/executeByToolNameAsync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(executeJson(
                                publishedTool.serviceGroup(),
                                publishedTool.toolName(),
                                "Immediately call terminateTool with finalAnswer as an empty string. Do not answer directly.",
                                Map.of("finalAnswer", "")
                        )))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.runId").isNotEmpty())
                .andExpect(jsonPath("$.rootRunId").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode submitJson = objectMapper.readTree(response);
        String runId = submitJson.get("runId").asText();
        assertThat(submitJson.get("rootRunId").asText()).isEqualTo(runId);

        JsonNode detail = waitForCompletedRun(runId);

        assertThat(detail.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(detail.get("steps")).hasSize(1);
        assertThat(detail.get("graphEvents")).hasSize(2);
        assertThat(detail.get("toolCalls"))
                .anySatisfy(toolCall -> assertThat(toolCall.get("toolKey").asText()).isEqualTo(CalculatorTools.TOOL_KEY));
        assertThat(detail.get("requestSource").asText()).isEqualTo("TEST");
        assertThat(detail.get("conversationId").asText()).isNotBlank();
        assertThat(detail.get("uploadKey").asText()).isNotBlank();
        assertThat(detail.get("run").get("id").asText()).isEqualTo(runId);
        assertThat(detail.get("run").get("status").asText()).isEqualTo("COMPLETED");
        assertThat(detail.get("invocationSnapshot").get("runId").asText()).isEqualTo(runId);
        assertThat(detail.get("invocationSnapshot").get("requestSource").asText()).isEqualTo("TEST");
        assertThat(detail.get("finalResult").asText()).isNotBlank();
    }

    @Test
    void rejectsMissingPublishedTool() throws Exception {
        mockMvc.perform(post("/api/executor/executeByToolNameSync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(executeJson(uniqueServiceGroup(), "missingTool")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message", containsString("Published agent not found")))
                .andExpect(jsonPath("$.path").value("/api/executor/executeByToolNameSync"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void rejectsDisabledPublishedTool() throws Exception {
        PublishedTool publishedTool = createPublishedTool("disabledTool");

        mockMvc.perform(patch("/api/published-agents/{id}/enabled", publishedTool.publishedAgentId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("enabled", false))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/executor/executeByToolNameSync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(executeJson(publishedTool.serviceGroup(), publishedTool.toolName())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("Published agent not found")));
    }

    @Test
    void terminableToolCompletesRunEarlyAndSkipsLaterSteps() throws Exception {
        PublishedTool publishedTool = publishTemplate("terminateTool", createTerminateTemplate("early-final-answer"));

        String response = mockMvc.perform(post("/api/executor/executeByToolNameSync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(executeJson(publishedTool.serviceGroup(), publishedTool.toolName())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.finalResult", containsString("early-final-answer")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String runId = objectMapper.readTree(response).get("runId").asText();
        JsonNode detail = objectMapper.readTree(mockMvc.perform(get("/api/executor/details/{runId}", runId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());

        assertThat(detail.get("steps")).hasSize(1);
        assertThat(detail.get("steps").get(0).get("stepOrder").asInt()).isEqualTo(1);
        assertThat(detail.get("graphEvents"))
                .allSatisfy(event -> assertThat(event.get("graphNodeId").asText()).isNotEqualTo("step_2"));
        assertThat(detail.get("toolCalls"))
                .anySatisfy(toolCall -> {
                    assertThat(toolCall.get("toolKey").asText()).isEqualTo(TerminateTools.TOOL_KEY);
                    assertThat(toolCall.get("terminable").asBoolean()).isTrue();
                    assertThat(toolCall.get("status").asText()).isEqualTo("COMPLETED");
                });
    }

    @Test
    void terminateToolWithBlankFinalAnswerFailsRun() throws Exception {
        PublishedTool publishedTool = publishTemplate("blankTerminateTool", createBlankTerminateTemplate());

        String response = mockMvc.perform(post("/api/executor/executeByToolNameSync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(executeJson(publishedTool.serviceGroup(), publishedTool.toolName())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.errorMessage", containsString("finalAnswer")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String runId = objectMapper.readTree(response).get("runId").asText();
        JsonNode detail = objectMapper.readTree(mockMvc.perform(get("/api/executor/details/{runId}", runId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());

        assertThat(detail.get("status").asText()).isEqualTo("FAILED");
        assertThat(detail.get("steps")).hasSize(1);
        assertThat(detail.get("steps").get(0).get("status").asText()).isEqualTo("FAILED");
        assertThat(detail.get("toolCalls"))
                .anySatisfy(toolCall -> {
                    assertThat(toolCall.get("toolKey").asText()).isEqualTo(TerminateTools.TOOL_KEY);
                    assertThat(toolCall.get("terminable").asBoolean()).isTrue();
                    assertThat(toolCall.get("status").asText()).isEqualTo("FAILED");
                });
    }

    @Test
    void publishedFuncAgentCanBeCalledAsToolByParentAgent() throws Exception {
        String childFinalResult = "child-calc-analysis-result";
        PublishedTool childTool = publishTemplate(
                "calcAnalysis",
                "math" + UUID.randomUUID().toString().replace("-", ""),
                createChildFuncAgentTemplate(childFinalResult)
        );
        PublishedTool parentTool = publishTemplate(
                "parentFuncAgentCaller",
                createParentFuncAgentTemplate(childTool.serviceGroup(), childTool.toolName())
        );

        String response = mockMvc.perform(post("/api/executor/executeByToolNameSync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(executeJson(
                                parentTool.serviceGroup(),
                                parentTool.toolName(),
                                "Call the child Func-Agent now and return its result.",
                                Map.of()
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String parentRunId = objectMapper.readTree(response).get("runId").asText();
        JsonNode parentDetail = objectMapper.readTree(mockMvc.perform(get("/api/executor/details/{runId}", parentRunId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());

        JsonNode parentToolCall = firstToolCall(parentDetail, FuncAgentToolCallback.TOOL_KEY);
        assertThat(parentToolCall).isNotNull();
        assertThat(parentToolCall.get("toolName").asText()).isEqualTo("callFuncAgentTool");
        assertThat(parentToolCall.get("childRunId").asText()).isNotBlank();
        assertThat(parentToolCall.get("resultJson").asText()).contains(childFinalResult);

        String childRunId = parentToolCall.get("childRunId").asText();
        AgentRun parentRun = agentRunRepository.findById(parentRunId).orElseThrow();
        AgentRun childRun = agentRunRepository.findById(childRunId).orElseThrow();
        assertThat(childRun.getStatus().name()).isEqualTo("COMPLETED");
        assertThat(childRun.getFinalResult()).contains(childFinalResult);
        assertThat(childRun.getRootRunId()).isEqualTo(parentRun.getRootRunId());
        assertThat(childRun.getParentRunId()).isEqualTo(parentRun.getCurrentRunId());
        assertThat(childRun.getCurrentRunId()).isEqualTo(childRun.getId());
        assertThat(childRun.getRunDepth()).isEqualTo(parentRun.getRunDepth() + 1);
        assertThat(childRun.getToolCallId()).isEqualTo(parentToolCall.get("id").asText());

        assertThat(parentDetail.get("childRuns"))
                .anySatisfy(child -> {
                    assertThat(child.get("id").asText()).isEqualTo(childRunId);
                    assertThat(child.get("status").asText()).isEqualTo("COMPLETED");
                    assertThat(child.get("finalResult").asText()).contains(childFinalResult);
                });
    }

    @Test
    void forbiddenToolPolicyCompletesWithNoToolCalls() throws Exception {
        PublishedTool publishedTool = publishTemplate("forbiddenToolPolicy", createForbiddenToolTemplate());

        String response = mockMvc.perform(post("/api/executor/executeByToolNameSync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(executeJson(
                                publishedTool.serviceGroup(),
                                publishedTool.toolName(),
                                "Answer directly with exactly: direct-forbidden-answer",
                                Map.of()
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String runId = objectMapper.readTree(response).get("runId").asText();
        JsonNode detail = objectMapper.readTree(mockMvc.perform(get("/api/executor/details/{runId}", runId))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());

        assertThat(detail.get("toolCalls")).isEmpty();
        assertThat(detail.get("steps")).hasSize(1);
        assertThat(detail.get("steps").get(0).get("status").asText()).isEqualTo("COMPLETED");
        assertThat(detail.get("steps").get(0).get("requiredToolsJson").asText()).isEqualTo("[]");
    }

    @Test
    void rejectsMissingRunDetails() throws Exception {
        String missingRunId = UUID.randomUUID().toString();

        mockMvc.perform(get("/api/executor/details/{runId}", missingRunId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message", containsString("Agent run not found")))
                .andExpect(jsonPath("$.path").value("/api/executor/details/" + missingRunId))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    private JsonNode waitForCompletedRun(String runId) throws Exception {
        JsonNode lastDetail = null;
        for (int i = 0; i < 60; i++) {
            String detailResponse = mockMvc.perform(get("/api/executor/details/{runId}", runId))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            lastDetail = objectMapper.readTree(detailResponse);
            if ("COMPLETED".equals(lastDetail.get("status").asText())) {
                return lastDetail;
            }
            if ("FAILED".equals(lastDetail.get("status").asText())) {
                return lastDetail;
            }
            Thread.sleep(1000);
        }
        return lastDetail;
    }

    private String executeJson(String serviceGroup, String toolName) throws Exception {
        return executeJson(
                serviceGroup,
                toolName,
                "Use calculatorTool to calculate this exact expression before answering: (12 + 8) * 3 / 5",
                Map.of("expression", "(12 + 8) * 3 / 5")
        );
    }

    private String executeJson(String serviceGroup,
                               String toolName,
                               String input,
                               Map<String, Object> inputParams) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "serviceGroup", serviceGroup,
                "toolName", toolName,
                "input", input,
                "inputParams", inputParams,
                "requestSource", "TEST",
                "conversationId", "conversation-" + UUID.randomUUID(),
                "uploadKey", "upload-" + UUID.randomUUID()
        ));
    }

    private PublishedTool createPublishedTool(String toolName) throws Exception {
        String templateId = createTemplate();
        return publishTemplate(toolName, templateId);
    }

    private PublishedTool publishTemplate(String toolName, String templateId) throws Exception {
        String serviceGroup = uniqueServiceGroup();
        return publishTemplate(toolName, serviceGroup, templateId);
    }

    private PublishedTool publishTemplate(String toolName, String serviceGroup, String templateId) throws Exception {
        PublishedAgentResponse response = publishedFuncAgentService.publish(new PublishAgentRequest(
                templateId,
                toolName,
                serviceGroup,
                "Executor test tool",
                "{\"type\":\"object\"}",
                true
        ));
        return new PublishedTool(response.id(), serviceGroup, toolName);
    }

    private String createTemplate() throws Exception {
        String response = mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Executor Template " + UUID.randomUUID(),
                                "description", "Template used by executor tests",
                                "outputSpec", "Final numeric answer",
                                "steps", List.of(
                                        Map.of(
                                                "stepOrder", 1,
                                                "agentName", "Executor Calculator Agent",
                                                "instruction", """
                                                        You must use calculatorTool for arithmetic.
                                                        Calculate the expression (12 + 8) * 3 / 5 using calculatorTool before answering.
                                                        Answer with the final numeric result after the tool returns.
                                                        """,
                                                "expectedOutput", "The final numeric result.",
                                                "modelName", "qwen-plus",
                                                "allowedToolKeys", List.of(CalculatorTools.TOOL_KEY),
                                                "requiredToolKeys", List.of(CalculatorTools.TOOL_KEY),
                                                "toolChoicePolicy", "REQUIRED_ALL",
                                                "outputContractJson", "{\"type\":\"text\",\"mustContain\":\"12\"}"
                                        )
                                )
                        ))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("id").asText();
    }

    private String createTerminateTemplate(String finalAnswer) throws Exception {
        String response = mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Terminate Template " + UUID.randomUUID(),
                                "description", "Template used by terminate tool tests",
                                "outputSpec", "Final answer from terminateTool",
                                "steps", List.of(
                                        Map.of(
                                                "stepOrder", 1,
                                                "agentName", "Terminating Agent",
                                                "instruction", """
                                                        You must immediately call terminateTool using a native tool call.
                                                        Set the finalAnswer argument exactly to: early-final-answer
                                                        Do not write a direct answer. Do not call any other tool.
                                                        """,
                                                "expectedOutput", "early-final-answer",
                                                "modelName", "qwen-plus",
                                                "allowedToolKeys", List.of(TerminateTools.TOOL_KEY),
                                                "requiredToolKeys", List.of(TerminateTools.TOOL_KEY),
                                                "toolChoicePolicy", "TERMINATE_REQUIRED"
                                        ),
                                        Map.of(
                                                "stepOrder", 2,
                                                "agentName", "Should Not Run",
                                                "instruction", "This step must not run if terminateTool worked.",
                                                "expectedOutput", "should-not-run",
                                                "modelName", "qwen-plus",
                                                "allowedToolKeys", List.of()
                                        )
                                )
                        ))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(finalAnswer).isEqualTo("early-final-answer");
        return objectMapper.readTree(response).get("id").asText();
    }

    private String createBlankTerminateTemplate() throws Exception {
        String response = mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Blank Terminate Template " + UUID.randomUUID(),
                                "description", "Template used by blank terminate tool tests",
                                "outputSpec", "Failure when finalAnswer is blank",
                                "steps", List.of(
                                        Map.of(
                                                "stepOrder", 1,
                                                "agentName", "Blank Terminating Agent",
                                                "instruction", """
                                                        You must immediately call terminateTool.
                                                        Use finalAnswer as an empty string.
                                                        The finalAnswer argument must be exactly empty, with no spaces or words.
                                                        Do not answer directly.
                                                        """,
                                                "expectedOutput", "failure",
                                                "modelName", "qwen-plus",
                                                "allowedToolKeys", List.of(TerminateTools.TOOL_KEY),
                                                "requiredToolKeys", List.of(TerminateTools.TOOL_KEY),
                                                "toolChoicePolicy", "TERMINATE_REQUIRED"
                                        ),
                                        Map.of(
                                                "stepOrder", 2,
                                                "agentName", "Should Not Run After Blank Termination",
                                                "instruction", "This step must not run after terminateTool fails.",
                                                "expectedOutput", "should-not-run",
                                                "modelName", "qwen-plus",
                                                "allowedToolKeys", List.of()
                                        )
                                )
                        ))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("id").asText();
    }

    private String createChildFuncAgentTemplate(String finalResult) throws Exception {
        String response = mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Child Func Agent Template " + UUID.randomUUID(),
                                "description", "Child Func-Agent used by callFuncAgentTool tests",
                                "outputSpec", "Final result from child agent",
                                "steps", List.of(
                                        Map.of(
                                                "stepOrder", 1,
                                                "agentName", "Child Calc Analysis Agent",
                                                "instruction", """
                                                        You must immediately call terminateTool using a native tool call.
                                                        Set finalAnswer exactly to: %s
                                                        Do not answer directly.
                                                        """.formatted(finalResult),
                                                "expectedOutput", finalResult,
                                                "modelName", "qwen-plus",
                                                "allowedToolKeys", List.of(TerminateTools.TOOL_KEY),
                                                "requiredToolKeys", List.of(TerminateTools.TOOL_KEY),
                                                "toolChoicePolicy", "TERMINATE_REQUIRED"
                                        )
                                )
                        ))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("id").asText();
    }

    private String createParentFuncAgentTemplate(String childServiceGroup, String childToolName) throws Exception {
        String response = mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Parent Func Agent Template " + UUID.randomUUID(),
                                "description", "Parent Func-Agent used by callFuncAgentTool tests",
                                "outputSpec", "Final result from child func-agent tool",
                                "steps", List.of(
                                        Map.of(
                                                "stepOrder", 1,
                                                "agentName", "Parent Func Agent Caller",
                                                "instruction", """
                                                        You must call callFuncAgentTool using a native tool call.
                                                        Use these exact arguments:
                                                        serviceGroup: %s
                                                        toolName: %s
                                                        input: Return the child final result.
                                                        inputParams: {}
                                                        After the tool returns, answer by copying the finalResult from the tool result.
                                                        Do not answer directly before calling the tool.
                                                        """.formatted(childServiceGroup, childToolName),
                                                "expectedOutput", "The child final result.",
                                                "modelName", "qwen-plus",
                                                "allowedToolKeys", List.of(FuncAgentToolCallback.TOOL_KEY),
                                                "requiredToolKeys", List.of(FuncAgentToolCallback.TOOL_KEY),
                                                "toolChoicePolicy", "REQUIRED_ALL"
                                        )
                                )
                        ))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("id").asText();
    }

    private String createForbiddenToolTemplate() throws Exception {
        String response = mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Forbidden Tool Template " + UUID.randomUUID(),
                                "description", "Template used by forbidden tool policy tests",
                                "outputSpec", "Direct answer without tools",
                                "steps", List.of(
                                        Map.of(
                                                "stepOrder", 1,
                                                "agentName", "Direct Answer Agent",
                                                "instruction", """
                                                        Do not call tools.
                                                        Answer directly with exactly: direct-forbidden-answer
                                                        """,
                                                "expectedOutput", "direct-forbidden-answer",
                                                "modelName", "qwen-plus",
                                                "allowedToolKeys", List.of(),
                                                "requiredToolKeys", List.of(),
                                                "toolChoicePolicy", "FORBIDDEN"
                                        )
                                )
                        ))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("id").asText();
    }

    private JsonNode firstToolCall(JsonNode detail, String toolKey) {
        for (JsonNode toolCall : detail.get("toolCalls")) {
            if (toolKey.equals(toolCall.get("toolKey").asText())) {
                return toolCall;
            }
        }
        return null;
    }

    private String uniqueServiceGroup() {
        return "executor" + UUID.randomUUID().toString().replace("-", "");
    }

    private record PublishedTool(String publishedAgentId, String serviceGroup, String toolName) {
    }
}
