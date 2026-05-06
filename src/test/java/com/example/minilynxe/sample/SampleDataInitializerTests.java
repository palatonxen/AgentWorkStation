package com.example.minilynxe.sample;

import com.example.minilynxe.executor.ExecutorFacadeService;
import com.example.minilynxe.executor.dto.ExecuteToolRequest;
import com.example.minilynxe.executor.dto.RunResultResponse;
import com.example.minilynxe.publish.PublishedFuncAgentRepository;
import com.example.minilynxe.recorder.RunDetailQueryService;
import com.example.minilynxe.recorder.RunStatus;
import com.example.minilynxe.recorder.dto.RunDetailResponse;
import com.example.minilynxe.recorder.dto.ToolCallRecordResponse;
import com.example.minilynxe.runtime.RequestSource;
import com.example.minilynxe.template.FuncAgentTemplateRepository;
import com.example.minilynxe.tool.CalculatorTools;
import com.example.minilynxe.tooling.FuncAgentToolCallback;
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

    @Autowired
    private RunDetailQueryService runDetailQueryService;

    @Test
    void initializesRealSampleTemplatesAndPublishedTools() {
        assertThat(templateRepository.countByName("Sample Math Calc Analysis Agent")).isEqualTo(1);
        assertThat(templateRepository.countByName("Sample Article Summary Agent")).isEqualTo(1);
        assertThat(templateRepository.countByName("Sample Parent Calc Reporter Agent")).isEqualTo(1);
        assertThat(publishedAgentRepository.countByServiceGroupAndToolName("writing", "articleSummary")).isEqualTo(1);
        assertThat(publishedAgentRepository.countByServiceGroupAndToolName("math", "calcAnalysis")).isEqualTo(1);
        assertThat(publishedAgentRepository.countByServiceGroupAndToolName("demo", "parentCalcReporter")).isEqualTo(1);
    }

    @Test
    void repeatedInitializationDoesNotCreateDuplicates() {
        sampleDataInitializer.initializeSamples();
        sampleDataInitializer.initializeSamples();

        assertThat(templateRepository.countByName("Sample Math Calc Analysis Agent")).isEqualTo(1);
        assertThat(templateRepository.countByName("Sample Article Summary Agent")).isEqualTo(1);
        assertThat(templateRepository.countByName("Sample Parent Calc Reporter Agent")).isEqualTo(1);
        assertThat(publishedAgentRepository.countByServiceGroupAndToolName("writing", "articleSummary")).isEqualTo(1);
        assertThat(publishedAgentRepository.countByServiceGroupAndToolName("math", "calcAnalysis")).isEqualTo(1);
        assertThat(publishedAgentRepository.countByServiceGroupAndToolName("demo", "parentCalcReporter")).isEqualTo(1);
    }

    @Test
    void mathCalcAnalysisCallsCalculatorTool() {
        RunResultResponse response = executorFacadeService.executeByToolNameSync(new ExecuteToolRequest(
                "math",
                "calcAnalysis",
                "Calculate exactly (12 + 8) * 3 / 5 and explain the result briefly.",
                Map.of("expression", "(12 + 8) * 3 / 5"),
                RequestSource.TEST,
                "sample-math-test-conversation",
                null
        ));

        assertThat(response.status())
                .as("run error: %s", response.errorMessage())
                .isEqualTo(RunStatus.COMPLETED);
        assertThat(response.runId()).isNotBlank();
        assertThat(response.finalResult()).isNotBlank();

        RunDetailResponse detail = runDetailQueryService.getRunDetail(response.runId());
        assertThat(detail.toolCalls())
                .extracting(ToolCallRecordResponse::toolKey)
                .contains(CalculatorTools.TOOL_KEY);
    }

    @Test
    void parentCalcReporterCallsFuncAgentToolAndCreatesChildRun() {
        RunResultResponse response = executorFacadeService.executeByToolNameSync(new ExecuteToolRequest(
                "demo",
                "parentCalcReporter",
                "Ask math.calcAnalysis to calculate exactly 7 * (8 + 2), then report the result.",
                Map.of("expression", "7 * (8 + 2)"),
                RequestSource.TEST,
                "sample-parent-test-conversation",
                null
        ));

        assertThat(response.status())
                .as("run error: %s", response.errorMessage())
                .isEqualTo(RunStatus.COMPLETED);
        assertThat(response.runId()).isNotBlank();
        assertThat(response.finalResult()).isNotBlank();

        RunDetailResponse detail = runDetailQueryService.getRunDetail(response.runId());
        assertThat(detail.toolCalls())
                .extracting(ToolCallRecordResponse::toolKey)
                .contains(FuncAgentToolCallback.TOOL_KEY);
        assertThat(detail.childRuns()).isNotEmpty();
        assertThat(detail.childRuns().get(0).status()).isEqualTo(RunStatus.COMPLETED);
        assertThat(detail.toolCalls().stream()
                        .filter(toolCall -> FuncAgentToolCallback.TOOL_KEY.equals(toolCall.toolKey()))
                        .map(ToolCallRecordResponse::childRunId))
                .anySatisfy(childRunId -> assertThat(childRunId).isNotBlank());
    }
}
