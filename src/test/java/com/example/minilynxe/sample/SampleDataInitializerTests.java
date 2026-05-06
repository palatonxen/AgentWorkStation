package com.example.minilynxe.sample;

import com.example.minilynxe.executor.ExecutorFacadeService;
import com.example.minilynxe.executor.dto.ExecuteToolRequest;
import com.example.minilynxe.executor.dto.RunResultResponse;
import com.example.minilynxe.publish.PublishedFuncAgentRepository;
import com.example.minilynxe.recorder.RunStatus;
import com.example.minilynxe.runtime.RequestSource;
import com.example.minilynxe.template.FuncAgentTemplateRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestPropertySource(properties = {
        "mini-lynxe.init-sample-data=true"
})
class SampleDataInitializerTests {

    @Autowired
    private SampleDataInitializer sampleDataInitializer;

    @Autowired
    private FuncAgentTemplateRepository templateRepository;

    @Autowired
    private PublishedFuncAgentRepository publishedAgentRepository;

    @Autowired
    private ExecutorFacadeService executorFacadeService;

    @Test
    void initializesTwoSampleTemplatesAndPublishedTools() {
        assertThat(templateRepository.countByName("文章总结助手")).isEqualTo(1);
        assertThat(templateRepository.countByName("计算分析助手")).isEqualTo(1);
        assertThat(publishedAgentRepository.countByServiceGroupAndToolName("writing", "articleSummary")).isEqualTo(1);
        assertThat(publishedAgentRepository.countByServiceGroupAndToolName("math", "calcAnalysis")).isEqualTo(1);
    }

    @Test
    void repeatedInitializationDoesNotCreateDuplicates() {
        sampleDataInitializer.initializeSamples();
        sampleDataInitializer.initializeSamples();

        assertThat(templateRepository.countByName("文章总结助手")).isEqualTo(1);
        assertThat(templateRepository.countByName("计算分析助手")).isEqualTo(1);
        assertThat(publishedAgentRepository.countByServiceGroupAndToolName("writing", "articleSummary")).isEqualTo(1);
        assertThat(publishedAgentRepository.countByServiceGroupAndToolName("math", "calcAnalysis")).isEqualTo(1);
    }

    @Test
    void samplePublishedToolCanBeExecuted() {
        RunResultResponse response = executorFacadeService.executeByToolNameSync(new ExecuteToolRequest(
                "math",
                "calcAnalysis",
                "计算 1 + 2 * 3 并说明结果。",
                Map.of("expression", "1 + 2 * 3"),
                RequestSource.TEST,
                "sample-test-conversation",
                null
        ));

        assertThat(response.status())
                .as("run error: %s", response.errorMessage())
                .isEqualTo(RunStatus.COMPLETED);
        assertThat(response.runId()).isNotBlank();
        assertThat(response.finalResult()).isNotBlank();
    }
}
