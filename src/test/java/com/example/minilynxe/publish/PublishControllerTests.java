package com.example.minilynxe.publish;

import com.example.minilynxe.exception.NotFoundException;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.ai.dashscope.api-key=")
class PublishControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PublishedFuncAgentService publishedAgentService;

    @Test
    void publishesExistingTemplateAndQueriesIt() throws Exception {
        String templateId = createTemplate();
        String serviceGroup = uniqueServiceGroup();

        String response = publishAgent(templateId, serviceGroup, "articleSummary")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.templateId").value(templateId))
                .andExpect(jsonPath("$.serviceGroup").value(serviceGroup))
                .andExpect(jsonPath("$.toolName").value("articleSummary"))
                .andExpect(jsonPath("$.enabled").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String publishedAgentId = objectMapper.readTree(response).get("id").asText();

        mockMvc.perform(get("/api/published-agents/{id}", publishedAgentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(publishedAgentId));

        mockMvc.perform(get("/api/published-agents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(publishedAgentId)).exists());
    }

    @Test
    void rejectsPublishingMissingTemplate() throws Exception {
        mockMvc.perform(post("/api/published-agents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(publishAgentJson(UUID.randomUUID().toString(), uniqueServiceGroup(), "missingTemplateTool")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message", containsString("Template not found")))
                .andExpect(jsonPath("$.path").value("/api/published-agents"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void rejectsDuplicateToolNameInSameServiceGroup() throws Exception {
        String templateId = createTemplate();
        String serviceGroup = uniqueServiceGroup();

        publishAgent(templateId, serviceGroup, "duplicateTool")
                .andExpect(status().isCreated());

        publishAgent(templateId, serviceGroup, "duplicateTool")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("already exists")));
    }

    @Test
    void rejectsInvalidParameterSchemaJson() throws Exception {
        String templateId = createTemplate();

        mockMvc.perform(post("/api/published-agents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "templateId", templateId,
                                "serviceGroup", uniqueServiceGroup(),
                                "toolName", "invalidSchemaTool",
                                "parameterSchemaJson", "{not-json"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message", containsString("valid JSON")))
                .andExpect(jsonPath("$.path").value("/api/published-agents"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void disablesAndReEnablesPublishedAgent() throws Exception {
        String templateId = createTemplate();
        String serviceGroup = uniqueServiceGroup();

        String response = publishAgent(templateId, serviceGroup, "toggleTool")
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String publishedAgentId = objectMapper.readTree(response).get("id").asText();

        mockMvc.perform(patch("/api/published-agents/{id}/enabled", publishedAgentId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("enabled", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        assertThatThrownBy(() -> publishedAgentService.findEnabledByServiceGroupAndToolName(serviceGroup, "toggleTool"))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Published agent not found");

        mockMvc.perform(patch("/api/published-agents/{id}/enabled", publishedAgentId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("enabled", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));

        PublishedFuncAgent enabledAgent = publishedAgentService.findEnabledByServiceGroupAndToolName(
                serviceGroup,
                "toggleTool"
        );
        assertThat(enabledAgent.getId()).isEqualTo(publishedAgentId);
    }

    @Test
    void deletesPublishedAgent() throws Exception {
        String templateId = createTemplate();
        String serviceGroup = uniqueServiceGroup();

        String response = publishAgent(templateId, serviceGroup, "deleteTool")
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String publishedAgentId = objectMapper.readTree(response).get("id").asText();

        mockMvc.perform(delete("/api/published-agents/{id}", publishedAgentId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/published-agents/{id}", publishedAgentId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value("/api/published-agents/" + publishedAgentId));
    }

    private org.springframework.test.web.servlet.ResultActions publishAgent(
            String templateId,
            String serviceGroup,
            String toolName
    ) throws Exception {
        return mockMvc.perform(post("/api/published-agents")
                .contentType(MediaType.APPLICATION_JSON)
                .content(publishAgentJson(templateId, serviceGroup, toolName)));
    }

    private String publishAgentJson(String templateId, String serviceGroup, String toolName) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "templateId", templateId,
                "serviceGroup", serviceGroup,
                "toolName", toolName,
                "description", "Published test agent",
                "parameterSchemaJson", "{\"type\":\"object\",\"properties\":{\"input\":{\"type\":\"string\"}}}"
        ));
    }

    private String createTemplate() throws Exception {
        String response = mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Published Agent Template " + UUID.randomUUID(),
                                "description", "Template used by publish tests",
                                "outputSpec", "Markdown result",
                                "steps", List.of(Map.of(
                                        "stepOrder", 1,
                                        "agentName", "Summary Agent",
                                        "instruction", "Summarize the input.",
                                        "allowedToolKeys", List.of("builtin.observationTool")
                                ))
                        ))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode json = objectMapper.readTree(response);
        return json.get("id").asText();
    }

    private String uniqueServiceGroup() {
        return "testGroup" + UUID.randomUUID().toString().replace("-", "");
    }
}
