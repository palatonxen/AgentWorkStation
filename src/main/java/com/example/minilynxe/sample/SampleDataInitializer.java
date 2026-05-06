package com.example.minilynxe.sample;

import com.example.minilynxe.publish.PublishedFuncAgent;
import com.example.minilynxe.publish.PublishedFuncAgentRepository;
import com.example.minilynxe.publish.PublishedFuncAgentService;
import com.example.minilynxe.publish.dto.PublishAgentRequest;
import com.example.minilynxe.template.FuncAgentStep;
import com.example.minilynxe.template.FuncAgentTemplate;
import com.example.minilynxe.template.FuncAgentTemplateRepository;
import com.example.minilynxe.template.ToolChoicePolicy;
import com.example.minilynxe.tool.CalculatorTools;
import com.example.minilynxe.tool.TerminateTools;
import com.example.minilynxe.tooling.FuncAgentToolCallback;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class SampleDataInitializer implements ApplicationRunner {

    private static final String PARAMETER_SCHEMA_JSON = """
            {
              "type": "object",
              "properties": {
                "input": {"type": "string"},
                "inputParams": {"type": "object"}
              }
            }
            """;

    private final boolean initSampleData;
    private final FuncAgentTemplateRepository templateRepository;
    private final PublishedFuncAgentRepository publishedAgentRepository;
    private final PublishedFuncAgentService publishedFuncAgentService;

    public SampleDataInitializer(
            @Value("${mini-lynxe.init-sample-data:false}") boolean initSampleData,
            FuncAgentTemplateRepository templateRepository,
            PublishedFuncAgentRepository publishedAgentRepository,
            PublishedFuncAgentService publishedFuncAgentService
    ) {
        this.initSampleData = initSampleData;
        this.templateRepository = templateRepository;
        this.publishedAgentRepository = publishedAgentRepository;
        this.publishedFuncAgentService = publishedFuncAgentService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (initSampleData) {
            initializeSamples();
        }
    }

    @Transactional
    public void initializeSamples() {
        FuncAgentTemplate calcTemplate = upsertTemplate(calcAnalysisTemplate());
        publishOrRepair(calcTemplate, "math", "calcAnalysis", "Real calculator analysis Func-Agent");

        FuncAgentTemplate articleTemplate = upsertTemplate(articleSummaryTemplate());
        publishOrRepair(articleTemplate, "writing", "articleSummary", "Real article summary Func-Agent");

        FuncAgentTemplate parentTemplate = upsertTemplate(parentCalcReporterTemplate());
        publishOrRepair(parentTemplate, "demo", "parentCalcReporter", "Parent Func-Agent that calls math.calcAnalysis");
    }

    private FuncAgentTemplate upsertTemplate(FuncAgentTemplate candidate) {
        return templateRepository.findFirstByName(candidate.getName())
                .map(existing -> updateTemplate(existing, candidate))
                .orElseGet(() -> templateRepository.save(candidate));
    }

    private FuncAgentTemplate updateTemplate(FuncAgentTemplate existing, FuncAgentTemplate candidate) {
        existing.setDescription(candidate.getDescription());
        existing.setOutputSpec(candidate.getOutputSpec());
        existing.setMaxStepsPerAgent(candidate.getMaxStepsPerAgent());
        existing.getSteps().clear();
        candidate.getSteps().forEach(existing::addStep);
        return templateRepository.save(existing);
    }

    private void publishOrRepair(
            FuncAgentTemplate template,
            String serviceGroup,
            String toolName,
            String description
    ) {
        publishedAgentRepository.findByServiceGroupAndToolName(serviceGroup, toolName)
                .ifPresentOrElse(
                        existing -> repairPublishedAgent(existing, template, description),
                        () -> publishedFuncAgentService.publish(new PublishAgentRequest(
                                template.getId(),
                                toolName,
                                serviceGroup,
                                description,
                                PARAMETER_SCHEMA_JSON,
                                true
                        ))
                );
    }

    private void repairPublishedAgent(
            PublishedFuncAgent existing,
            FuncAgentTemplate template,
            String description
    ) {
        existing.setTemplateId(template.getId());
        existing.setDescription(description);
        existing.setParameterSchemaJson(PARAMETER_SCHEMA_JSON);
        existing.setEnabled(true);
        publishedAgentRepository.save(existing);
    }

    private FuncAgentTemplate calcAnalysisTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Sample Math Calc Analysis Agent");
        template.setDescription("Understands an arithmetic request, calls calculatorTool, and terminates with a final answer.");
        template.setOutputSpec("A concise final answer with the computed result.");
        template.setMaxStepsPerAgent(3);
        template.addStep(step(
                1,
                "Problem Understanding Agent",
                """
                        Read the user input and identify the arithmetic expression that must be calculated.
                        Do not call tools in this step.
                        Pass the exact expression and the requested answer format to the next step.
                        """,
                "The exact arithmetic expression and answer goal.",
                List.of(),
                List.of(),
                ToolChoicePolicy.FORBIDDEN
        ));
        template.addStep(step(
                2,
                "Calculation Agent",
                """
                        You must call calculatorTool using the arithmetic expression from the user input or inputParams.expression.
                        Use a native tool call. Do not write a JSON toolCall in your message.
                        After calculatorTool returns, summarize the numeric result for the next step.
                        """,
                "The calculatorTool result and a short calculation note.",
                List.of(CalculatorTools.TOOL_KEY),
                List.of(CalculatorTools.TOOL_KEY),
                ToolChoicePolicy.REQUIRED_ALL
        ));
        template.addStep(step(
                3,
                "Answer Generation Agent",
                """
                        Produce the final answer from the calculation result.
                        You must call terminateTool with finalAnswer set to the complete final answer.
                        Use a native tool call. Do not write a JSON toolCall in your message.
                        """,
                "The final answer returned through terminateTool.",
                List.of(TerminateTools.TOOL_KEY),
                List.of(TerminateTools.TOOL_KEY),
                ToolChoicePolicy.TERMINATE_REQUIRED
        ));
        return template;
    }

    private FuncAgentTemplate articleSummaryTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Sample Article Summary Agent");
        template.setDescription("Identifies a topic, extracts key points, and terminates with a structured article summary.");
        template.setOutputSpec("A concise Markdown summary with topic, key points, and conclusion.");
        template.setMaxStepsPerAgent(3);
        template.addStep(step(
                1,
                "Topic Identification Agent",
                """
                        Identify the article topic, audience, and central question.
                        Do not call tools in this step.
                        """,
                "Topic, audience, and central question.",
                List.of(),
                List.of(),
                ToolChoicePolicy.FORBIDDEN
        ));
        template.addStep(step(
                2,
                "Claim Extraction Agent",
                """
                        Extract the main claims, supporting facts, and useful details from the article.
                        Do not call tools in this step.
                        """,
                "A concise list of main claims and supporting facts.",
                List.of(),
                List.of(),
                ToolChoicePolicy.FORBIDDEN
        ));
        template.addStep(step(
                3,
                "Report Generation Agent",
                """
                        Write the final Markdown summary using the previous step outputs.
                        You must call terminateTool with finalAnswer set to the complete Markdown summary.
                        Use a native tool call. Do not write a JSON toolCall in your message.
                        """,
                "The final Markdown summary returned through terminateTool.",
                List.of(TerminateTools.TOOL_KEY),
                List.of(TerminateTools.TOOL_KEY),
                ToolChoicePolicy.TERMINATE_REQUIRED
        ));
        return template;
    }

    private FuncAgentTemplate parentCalcReporterTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Sample Parent Calc Reporter Agent");
        template.setDescription("Calls the published math.calcAnalysis Func-Agent and terminates with an integrated report.");
        template.setOutputSpec("A final report that includes the child Func-Agent result.");
        template.setMaxStepsPerAgent(2);
        template.addStep(step(
                1,
                "Child Calc Agent Caller",
                """
                        You must call callFuncAgentTool to invoke the child Func-Agent.
                        Use serviceGroup math and toolName calcAnalysis.
                        Pass the original user input as input and pass through any useful inputParams such as expression.
                        Use a native tool call. Do not write a JSON toolCall in your message.
                        After the child returns, summarize the child finalResult for the next step.
                        """,
                "The child math.calcAnalysis run result.",
                List.of(FuncAgentToolCallback.TOOL_KEY),
                List.of(FuncAgentToolCallback.TOOL_KEY),
                ToolChoicePolicy.REQUIRED_ALL
        ));
        template.addStep(step(
                2,
                "Parent Report Finalizer",
                """
                        Integrate the child Func-Agent finalResult into a short parent report.
                        You must call terminateTool with finalAnswer set to the complete report.
                        Use a native tool call. Do not write a JSON toolCall in your message.
                        """,
                "The parent report returned through terminateTool.",
                List.of(TerminateTools.TOOL_KEY),
                List.of(TerminateTools.TOOL_KEY),
                ToolChoicePolicy.TERMINATE_REQUIRED
        ));
        return template;
    }

    private FuncAgentStep step(
            int stepOrder,
            String agentName,
            String instruction,
            String expectedOutput,
            List<String> allowedToolKeys,
            List<String> requiredToolKeys,
            ToolChoicePolicy toolChoicePolicy
    ) {
        FuncAgentStep step = new FuncAgentStep();
        step.setStepOrder(stepOrder);
        step.setAgentName(agentName);
        step.setInstruction(instruction);
        step.setExpectedOutput(expectedOutput);
        step.setModelName("qwen-plus");
        step.setAllowedToolKeys(allowedToolKeys);
        step.setRequiredToolKeys(requiredToolKeys);
        step.setToolChoicePolicy(toolChoicePolicy);
        return step;
    }
}
