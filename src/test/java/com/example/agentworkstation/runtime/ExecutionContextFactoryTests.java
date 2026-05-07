package com.example.agentworkstation.runtime;

import com.example.agentworkstation.publish.PublishedFuncAgent;
import com.example.agentworkstation.publish.PublishedFuncAgentService;
import com.example.agentworkstation.publish.dto.PublishAgentRequest;
import com.example.agentworkstation.template.FuncAgentStep;
import com.example.agentworkstation.template.FuncAgentTemplate;
import com.example.agentworkstation.template.FuncAgentTemplateRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ExecutionContextFactoryTests {

    @Autowired
    private ExecutionContextFactory executionContextFactory;

    @Autowired
    private FuncAgentTemplateRepository templateRepository;

    @Autowired
    private PublishedFuncAgentService publishedFuncAgentService;

    @Test
    void createsRootContextWithExpectedFields() {
        FuncAgentTemplate template = createTemplate();
        PublishedFuncAgent published = createPublishedAgent(template);
        ExecuteToolRequest request = new ExecuteToolRequest(
                RequestSource.UI,
                "conversation-1",
                "upload-1",
                "Summarize this input",
                Map.of("topic", "runtime", "count", 2)
        );

        AgentExecutionContext context = executionContextFactory.createRootContext(request, published, template);

        assertThat(context.getRunId()).isNotBlank();
        assertThat(context.getRootRunId()).isEqualTo(context.getRunId());
        assertThat(context.getCurrentRunId()).isEqualTo(context.getRunId());
        assertThat(context.getParentRunId()).isNull();
        assertThat(context.getRunDepth()).isZero();
        assertThat(context.getRequestSource()).isEqualTo(RequestSource.UI);
        assertThat(context.getTemplateId()).isEqualTo(template.getId());
        assertThat(context.getTemplateName()).isEqualTo(template.getName());
        assertThat(context.getPublishedAgentId()).isEqualTo(published.getId());
        assertThat(context.getServiceGroup()).isEqualTo(published.getServiceGroup());
        assertThat(context.getToolName()).isEqualTo(published.getToolName());
        assertThat(context.getConversationId()).isEqualTo("conversation-1");
        assertThat(context.getUploadKey()).isEqualTo("upload-1");
        assertThat(context.getUserInput()).isEqualTo("Summarize this input");
        assertThat(context.getInputParams()).containsEntry("topic", "runtime").containsEntry("count", 2);
        assertThat(context.getVariables()).isEmpty();
        assertThat(context.getPreviousStepResults()).isEmpty();
        assertThat(context.getFinished()).isFalse();
        assertThat(context.getFinalResult()).isNull();
    }

    @Test
    void defaultsRequestSourceAndAllowsEmptyInputParams() {
        FuncAgentTemplate template = createTemplate();
        PublishedFuncAgent published = createPublishedAgent(template);
        ExecuteToolRequest request = new ExecuteToolRequest(
                null,
                null,
                null,
                "Default source input",
                null
        );

        AgentExecutionContext context = executionContextFactory.createRootContext(request, published, template);

        assertThat(context.getRequestSource()).isEqualTo(RequestSource.HTTP_REQUEST);
        assertThat(context.getConversationId()).isNull();
        assertThat(context.getInputParams()).isEmpty();
        assertThat(context.getPreviousStepResults()).isEmpty();
    }

    @Test
    void createsIndependentRootContexts() {
        FuncAgentTemplate template = createTemplate();
        PublishedFuncAgent published = createPublishedAgent(template);
        ExecuteToolRequest request = new ExecuteToolRequest(
                RequestSource.TEST,
                null,
                null,
                "Test input",
                Map.of("name", "agentWorkStation")
        );

        AgentExecutionContext first = executionContextFactory.createRootContext(request, published, template);
        AgentExecutionContext second = executionContextFactory.createRootContext(request, published, template);

        first.getVariables().put("onlyFirst", true);

        assertThat(first.getRunId()).isNotEqualTo(second.getRunId());
        assertThat(second.getVariables()).doesNotContainKey("onlyFirst");
    }

    private FuncAgentTemplate createTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Runtime Template " + UUID.randomUUID());
        template.setDescription("Template used by runtime tests");
        template.setOutputSpec("Markdown");
        template.setMaxStepsPerAgent(3);

        FuncAgentStep step = new FuncAgentStep();
        step.setStepOrder(1);
        step.setAgentName("Runtime Agent");
        step.setInstruction("Run with context");
        step.setModelName("qwen-plus");
        step.setExpectedOutput("Context output");
        step.setAllowedToolKeys(List.of("builtin.observationTool"));
        template.addStep(step);

        return templateRepository.save(template);
    }

    private PublishedFuncAgent createPublishedAgent(FuncAgentTemplate template) {
        String serviceGroup = "runtime" + UUID.randomUUID().toString().replace("-", "");
        publishedFuncAgentService.publish(new PublishAgentRequest(
                template.getId(),
                "runtimeTool",
                serviceGroup,
                "Runtime test tool",
                "{\"type\":\"object\"}",
                true
        ));
        return publishedFuncAgentService.findEnabledByServiceGroupAndToolName(serviceGroup, "runtimeTool");
    }
}
