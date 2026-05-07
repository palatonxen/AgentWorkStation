package com.example.agentworkstation.template;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FuncAgentTemplateControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createsAndQueriesTemplate() throws Exception {
        String response = mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleSummaryTemplateJson()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("文章总结助手"))
                .andExpect(jsonPath("$.maxStepsPerAgent").value(3))
                .andExpect(jsonPath("$.steps", hasSize(2)))
                .andExpect(jsonPath("$.steps[0].stepOrder").value(1))
                .andExpect(jsonPath("$.steps[1].stepOrder").value(2))
                .andExpect(jsonPath("$.steps[1].requiredToolKeys[0]").value("builtin.extractJsonTool"))
                .andExpect(jsonPath("$.steps[1].toolChoicePolicy").value("REQUIRED_ALL"))
                .andExpect(jsonPath("$.steps[1].outputContractJson").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode json = objectMapper.readTree(response);
        String templateId = json.get("id").asText();

        mockMvc.perform(get("/api/templates/{id}", templateId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(templateId))
                .andExpect(jsonPath("$.steps[0].allowedToolKeys[0]").value("builtin.observationTool"));

        mockMvc.perform(get("/api/templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].stepCount").exists());
    }

    @Test
    void defaultsMaxStepsPerAgentToThree() throws Exception {
        mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "默认轮次模板",
                                  "steps": [
                                    {
                                      "stepOrder": 1,
                                      "agentName": "测试 Agent",
                                      "instruction": "执行测试"
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.maxStepsPerAgent").value(3));
    }

    @Test
    void rejectsInvalidTemplateRequests() throws Exception {
        mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "重复步骤模板",
                                  "steps": [
                                    {
                                      "stepOrder": 1,
                                      "agentName": "Agent 1",
                                      "instruction": "第一步"
                                    },
                                    {
                                      "stepOrder": 1,
                                      "agentName": "Agent 2",
                                      "instruction": "第二步"
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Duplicate stepOrder")));

        mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "无步骤模板",
                                  "steps": []
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Template steps are required")));
    }

    @Test
    void deletesTemplate() throws Exception {
        String response = mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(articleSummaryTemplateJson()))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String templateId = objectMapper.readTree(response).get("id").asText();

        mockMvc.perform(delete("/api/templates/{id}", templateId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/templates/{id}", templateId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message", containsString("Template not found")))
                .andExpect(jsonPath("$.path").value("/api/templates/" + templateId))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void rejectsUnknownAllowedToolKey() throws Exception {
        mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "未知工具模板",
                                  "steps": [
                                    {
                                      "stepOrder": 1,
                                      "agentName": "测试 Agent",
                                      "instruction": "执行测试",
                                      "allowedToolKeys": ["unknown.tool"]
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message", containsString("Unknown toolKey")))
                .andExpect(jsonPath("$.path").value("/api/templates"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void rejectsInvalidToolPolicyRequests() throws Exception {
        mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Policy mismatch template",
                                  "steps": [
                                    {
                                      "stepOrder": 1,
                                      "agentName": "Policy Agent",
                                      "instruction": "Run policy validation",
                                      "allowedToolKeys": ["builtin.observationTool"],
                                      "requiredToolKeys": ["builtin.calculatorTool"],
                                      "toolChoicePolicy": "REQUIRED_ALL"
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("requiredToolKeys must be included")));

        mockMvc.perform(post("/api/templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Forbidden policy template",
                                  "steps": [
                                    {
                                      "stepOrder": 1,
                                      "agentName": "Policy Agent",
                                      "instruction": "Run policy validation",
                                      "allowedToolKeys": ["builtin.observationTool"],
                                      "toolChoicePolicy": "FORBIDDEN"
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("FORBIDDEN steps")));
    }

    private String articleSummaryTemplateJson() {
        return """
                {
                  "name": "文章总结助手",
                  "description": "把长文本总结成结构化 Markdown 报告",
                  "outputSpec": "输出中文 Markdown，总结主题和核心观点。",
                  "maxStepsPerAgent": 3,
                  "steps": [
                    {
                      "stepOrder": 2,
                      "agentName": "观点提取 Agent",
                      "instruction": "提取核心观点。",
                      "expectedOutput": "核心观点列表",
                      "modelName": "qwen-plus",
                      "allowedToolKeys": ["builtin.extractJsonTool"],
                      "requiredToolKeys": ["builtin.extractJsonTool"],
                      "toolChoicePolicy": "REQUIRED_ALL",
                      "outputContractJson": "{\\"type\\":\\"object\\",\\"required\\":[\\"summary\\"]}"
                    },
                    {
                      "stepOrder": 1,
                      "agentName": "主题识别 Agent",
                      "instruction": "识别文章主题。",
                      "expectedOutput": "一句话主题",
                      "modelName": "qwen-plus",
                      "allowedToolKeys": ["builtin.observationTool"],
                      "toolChoicePolicy": "AUTO"
                    }
                  ]
                }
                """;
    }
}
