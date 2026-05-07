package com.example.agentworkstation.integration;

import com.example.agentworkstation.publish.PublishedFuncAgentService;
import com.example.agentworkstation.executor.ExecutorFacadeService;
import com.example.agentworkstation.publish.dto.PublishAgentRequest;
import com.example.agentworkstation.publish.dto.PublishedAgentResponse;
import com.example.agentworkstation.recorder.AgentRunRepository;
import com.example.agentworkstation.recorder.RunDetailQueryService;
import com.example.agentworkstation.recorder.dto.RunDetailResponse;
import com.example.agentworkstation.template.FuncAgentStep;
import com.example.agentworkstation.template.FuncAgentTemplate;
import com.example.agentworkstation.template.FuncAgentTemplateRepository;
import com.example.agentworkstation.template.ToolChoicePolicy;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
public abstract class RealAgentIntegrationTestBase {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected PublishedFuncAgentService publishedFuncAgentService;

    @Autowired
    protected FuncAgentTemplateRepository templateRepository;

    @Autowired
    protected RunDetailQueryService runDetailQueryService;

    @Autowired
    protected AgentRunRepository agentRunRepository;

    @Autowired
    protected ExecutorFacadeService executorFacadeService;

    @BeforeAll
    static void requireRealDashScopeApiKey() {
        if (!StringUtils.hasText(System.getenv("AI_DASHSCOPE_API_KEY"))) {
            fail("AI_DASHSCOPE_API_KEY is required. Stage 14 real Agent integration tests do not skip without it.");
        }
    }

    protected PublishedTool publishTemplate(String serviceGroup, String toolName, FuncAgentTemplate template) {
        FuncAgentTemplate saved = templateRepository.save(template);
        PublishedAgentResponse published = publishedFuncAgentService.publish(new PublishAgentRequest(
                saved.getId(),
                toolName,
                serviceGroup,
                "Real integration test Func-Agent",
                "{\"type\":\"object\",\"properties\":{\"input\":{\"type\":\"string\"},\"inputParams\":{\"type\":\"object\"}}}",
                true
        ));
        return new PublishedTool(published.id(), serviceGroup, toolName, saved.getId());
    }

    protected JsonNode executeSync(String serviceGroup,
                                   String toolName,
                                   String input,
                                   Map<String, Object> inputParams) throws Exception {
        String response = mockMvc.perform(post("/api/executor/executeByToolNameSync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(executeJson(serviceGroup, toolName, input, inputParams)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response);
    }

    protected JsonNode submitAsync(String serviceGroup,
                                   String toolName,
                                   String input,
                                   Map<String, Object> inputParams) throws Exception {
        String response = mockMvc.perform(post("/api/executor/executeByToolNameAsync")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(executeJson(serviceGroup, toolName, input, inputParams)))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response);
    }

    protected JsonNode waitForTerminalDetail(String runId) throws Exception {
        JsonNode lastDetail = null;
        for (int i = 0; i < 90; i++) {
            String detailResponse = mockMvc.perform(get("/api/executor/details/{runId}", runId))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            lastDetail = objectMapper.readTree(detailResponse);
            String status = lastDetail.get("status").asText();
            if ("COMPLETED".equals(status) || "FAILED".equals(status)) {
                return lastDetail;
            }
            Thread.sleep(1000);
        }
        return lastDetail;
    }

    protected RunDetailResponse detail(String runId) {
        return runDetailQueryService.getRunDetail(runId);
    }

    protected FuncAgentStep step(int order,
                                 String agentName,
                                 String instruction,
                                 List<String> allowedTools,
                                 List<String> requiredTools,
                                 ToolChoicePolicy policy) {
        FuncAgentStep step = new FuncAgentStep();
        step.setStepOrder(order);
        step.setAgentName(agentName);
        step.setInstruction(instruction);
        step.setExpectedOutput("Real integration test output");
        step.setModelName("qwen-plus");
        step.setAllowedToolKeys(allowedTools);
        step.setRequiredToolKeys(requiredTools);
        step.setToolChoicePolicy(policy);
        return step;
    }

    protected String uniqueServiceGroup(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "");
    }

    private String executeJson(String serviceGroup,
                               String toolName,
                               String input,
                               Map<String, Object> inputParams) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "serviceGroup", serviceGroup,
                "toolName", toolName,
                "input", input,
                "inputParams", inputParams == null ? Map.of() : inputParams,
                "requestSource", "TEST",
                "conversationId", "conversation-" + UUID.randomUUID(),
                "uploadKey", "upload-" + UUID.randomUUID()
        ));
    }

    protected record PublishedTool(String id, String serviceGroup, String toolName, String templateId) {
    }
}
