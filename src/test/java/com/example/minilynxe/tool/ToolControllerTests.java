package com.example.minilynxe.tool;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.ai.dashscope.api-key=")
class ToolControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void listToolsReturnsToolDescriptors() throws Exception {
        mockMvc.perform(get("/api/tools"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.toolKey == 'builtin.observationTool')]").exists())
                .andExpect(jsonPath("$[?(@.toolKey == 'builtin.terminateTool' && @.terminable == true)]").exists())
                .andExpect(jsonPath("$[?(@.toolKey == 'mockMcp.searchTool')]").exists());
    }
}
