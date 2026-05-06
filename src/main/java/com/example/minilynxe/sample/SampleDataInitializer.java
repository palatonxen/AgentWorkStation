package com.example.minilynxe.sample;

import com.example.minilynxe.publish.PublishedFuncAgentRepository;
import com.example.minilynxe.publish.PublishedFuncAgentService;
import com.example.minilynxe.publish.dto.PublishAgentRequest;
import com.example.minilynxe.template.FuncAgentStep;
import com.example.minilynxe.template.FuncAgentTemplate;
import com.example.minilynxe.template.FuncAgentTemplateRepository;
import com.example.minilynxe.template.ToolChoicePolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class SampleDataInitializer implements ApplicationRunner {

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
        FuncAgentTemplate articleTemplate = findOrCreateTemplate(articleSummaryTemplate());
        publishIfMissing(articleTemplate, "writing", "articleSummary", "文章总结助手发布工具");

        FuncAgentTemplate calcTemplate = findOrCreateTemplate(calcAnalysisTemplate());
        publishIfMissing(calcTemplate, "math", "calcAnalysis", "计算分析助手发布工具");
    }

    private FuncAgentTemplate findOrCreateTemplate(FuncAgentTemplate candidate) {
        return templateRepository.findFirstByName(candidate.getName())
                .orElseGet(() -> templateRepository.save(candidate));
    }

    private void publishIfMissing(
            FuncAgentTemplate template,
            String serviceGroup,
            String toolName,
            String description
    ) {
        publishedAgentRepository.findByServiceGroupAndToolName(serviceGroup, toolName)
                .ifPresentOrElse(
                        existing -> repairPublishedAgentIfNeeded(existing, template, description),
                        () -> publishedFuncAgentService.publish(new PublishAgentRequest(
                                template.getId(),
                                toolName,
                                serviceGroup,
                                description,
                                "{\"type\":\"object\",\"properties\":{\"input\":{\"type\":\"string\"}}}",
                                true
                        ))
                );
    }

    private void repairPublishedAgentIfNeeded(
            com.example.minilynxe.publish.PublishedFuncAgent existing,
            FuncAgentTemplate template,
            String description
    ) {
        if (templateRepository.existsById(existing.getTemplateId())) {
            return;
        }
        existing.setTemplateId(template.getId());
        existing.setDescription(description);
        existing.setParameterSchemaJson("{\"type\":\"object\",\"properties\":{\"input\":{\"type\":\"string\"}}}");
        existing.setEnabled(true);
        publishedAgentRepository.save(existing);
    }

    private FuncAgentTemplate articleSummaryTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("文章总结助手");
        template.setDescription("识别文章主题、提取观点，并生成 Markdown 总结报告。");
        template.setOutputSpec("结构清晰的 Markdown 文章总结。");
        template.setMaxStepsPerAgent(3);
        template.addStep(step(
                1,
                "主题识别 Agent",
                "识别用户输入文章的主题、体裁和核心问题。",
                "文章主题和摘要方向。",
                List.of(),
                List.of(),
                ToolChoicePolicy.FORBIDDEN
        ));
        template.addStep(step(
                2,
                "观点提取 Agent",
                "提取文章中的核心观点、事实和可复用的 JSON 结构。",
                "核心观点列表和结构化信息。",
                List.of("builtin.observationTool", "builtin.extractJsonTool"),
                List.of(),
                ToolChoicePolicy.AUTO
        ));
        template.addStep(step(
                3,
                "报告生成 Agent",
                "基于前序结果生成 Markdown 总结报告；如果最终答案已完成，调用 terminateTool。",
                "最终 Markdown 报告。",
                List.of("builtin.markdownTool", "builtin.terminateTool"),
                List.of("builtin.terminateTool"),
                ToolChoicePolicy.TERMINATE_REQUIRED
        ));
        return template;
    }

    private FuncAgentTemplate calcAnalysisTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("计算分析助手");
        template.setDescription("理解计算问题、执行安全计算，并生成最终答案。");
        template.setOutputSpec("包含计算过程摘要和最终答案。");
        template.setMaxStepsPerAgent(3);
        template.addStep(step(
                1,
                "问题理解 Agent",
                "理解用户的计算问题，确认需要计算的表达式和输出目标。",
                "问题理解结果。",
                List.of(),
                List.of(),
                ToolChoicePolicy.FORBIDDEN
        ));
        template.addStep(step(
                2,
                "计算 Agent",
                "使用安全计算工具完成四则运算。",
                "计算结果。",
                List.of("builtin.calculatorTool"),
                List.of("builtin.calculatorTool"),
                ToolChoicePolicy.REQUIRED_ALL
        ));
        template.addStep(step(
                3,
                "答案生成 Agent",
                "整合前序结果并调用 terminateTool 输出最终答案。",
                "最终答案。",
                List.of("builtin.terminateTool"),
                List.of("builtin.terminateTool"),
                ToolChoicePolicy.TERMINATE_REQUIRED
        ));
        return template;
    }

    private FuncAgentStep step(
            int stepOrder,
            String agentName,
            String instruction,
            String expectedOutput,
            List<String> allowedToolKeys
    ) {
        return step(stepOrder, agentName, instruction, expectedOutput, allowedToolKeys, List.of(), ToolChoicePolicy.AUTO);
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
        step.setAllowedToolKeys(allowedToolKeys);
        step.setRequiredToolKeys(requiredToolKeys);
        step.setToolChoicePolicy(toolChoicePolicy);
        return step;
    }
}
