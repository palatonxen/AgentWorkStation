package com.example.minilynxe.executor;

import com.example.minilynxe.publish.PublishedFuncAgentService;
import com.example.minilynxe.publish.dto.PublishAgentRequest;
import com.example.minilynxe.publish.dto.PublishedAgentResponse;
import com.example.minilynxe.publish.dto.SetPublishedAgentEnabledRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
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
@TestPropertySource(properties = "spring.ai.dashscope.api-key=")
class ExecutorControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PublishedFuncAgentService publishedFuncAgentService;

    @Test
    void executesPublishedAgentSynchronously() throws Exception {
        PublishedTool publishedTool = createPublishedTool("syncTool");

        String response = mockMvc.perform(post("/api/executor/executeByToolNameSync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(executeJson(publishedTool.serviceGroup(), publishedTool.toolName())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.finalResult", containsString("Mock result for step 1: Executor Agent 1")))
                .andExpect(jsonPath("$.finalResult", containsString("Mock result for step 2: Executor Agent 2")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String runId = objectMapper.readTree(response).get("runId").asText();

        mockMvc.perform(get("/api/executor/details/{runId}", runId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(runId))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.steps.length()").value(2));
    }

    @Test
    void submitsPublishedAgentAsynchronouslyAndDetailsShowSteps() throws Exception {
        PublishedTool publishedTool = createPublishedTool("asyncTool");

        String response = mockMvc.perform(post("/api/executor/executeByToolNameAsync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(executeJson(publishedTool.serviceGroup(), publishedTool.toolName())))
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
        assertThat(detail.get("steps")).hasSize(2);
        assertThat(detail.get("finalResult").asText()).contains("Mock result for step 1: Executor Agent 1");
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
        for (int i = 0; i < 20; i++) {
            String detailResponse = mockMvc.perform(get("/api/executor/details/{runId}", runId))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            lastDetail = objectMapper.readTree(detailResponse);
            if ("COMPLETED".equals(lastDetail.get("status").asText())) {
                return lastDetail;
            }
            Thread.sleep(100);
        }
        return lastDetail;
    }

    private String executeJson(String serviceGroup, String toolName) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "serviceGroup", serviceGroup,
                "toolName", toolName,
                "input", "Execute this published agent",
                "inputParams", Map.of("topic", "executor"),
                "requestSource", "TEST",
                "conversationId", "conversation-" + UUID.randomUUID(),
                "uploadKey", "upload-" + UUID.randomUUID()
        ));
    }

    private PublishedTool createPublishedTool(String toolName) throws Exception {
        String templateId = createTemplate();
        String serviceGroup = uniqueServiceGroup();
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
                                "outputSpec", "Mock execution result",
                                "steps", List.of(
                                        Map.of(
                                                "stepOrder", 1,
                                                "agentName", "Executor Agent 1",
                                                "instruction", "Run first mock step.",
                                                "allowedToolKeys", List.of("builtin.observationTool")
                                        ),
                                        Map.of(
                                                "stepOrder", 2,
                                                "agentName", "Executor Agent 2",
                                                "instruction", "Run second mock step.",
                                                "allowedToolKeys", List.of("builtin.markdownTool")
                                        )
                                )
                        ))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("id").asText();
    }

    private String uniqueServiceGroup() {
        return "executor" + UUID.randomUUID().toString().replace("-", "");
    }

    private record PublishedTool(String publishedAgentId, String serviceGroup, String toolName) {
    }
}
