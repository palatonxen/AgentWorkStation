package com.example.minilynxe.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PageController.class)
class PageControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void indexReturnsHomePage() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Mini-Lynxe Workstation v2")));
    }

    @Test
    void mainPagesReturnOk() throws Exception {
        mockMvc.perform(get("/templates"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/templates/new"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/templates/test-template-id"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/published-agents"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/published-agents/new"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/runs/new"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/runs/test-run-id"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Run Detail")));
    }

    @Test
    void templateExampleIncludesToolPolicyFields() throws Exception {
        String appJs = Files.readString(Path.of("src/main/resources/static/app.js"));

        assertThat(appJs).contains("requiredToolKeys");
        assertThat(appJs).contains("toolChoicePolicy");
    }
}
