package com.example.agentworkstation.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DevChatController.class)
@TestPropertySource(properties = "spring.ai.dashscope.api-key=")
class DevChatControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void chatReturnsClearErrorWhenApiKeyIsMissing() throws Exception {
        mockMvc.perform(get("/api/dev/chat").param("message", "hello"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().string(containsString("AI_DASHSCOPE_API_KEY")));
    }
}
