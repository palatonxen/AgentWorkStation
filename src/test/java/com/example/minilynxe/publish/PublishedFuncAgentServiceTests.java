package com.example.minilynxe.publish;

import com.example.minilynxe.exception.BadRequestException;
import com.example.minilynxe.exception.NotFoundException;
import com.example.minilynxe.publish.dto.PublishAgentRequest;
import com.example.minilynxe.publish.dto.PublishedAgentResponse;
import com.example.minilynxe.publish.dto.SetPublishedAgentEnabledRequest;
import com.example.minilynxe.template.FuncAgentStep;
import com.example.minilynxe.template.FuncAgentTemplate;
import com.example.minilynxe.template.FuncAgentTemplateRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@TestPropertySource(properties = "spring.ai.dashscope.api-key=")
class PublishedFuncAgentServiceTests {

    @Autowired
    private PublishedFuncAgentService publishedFuncAgentService;

    @Autowired
    private FuncAgentTemplateRepository templateRepository;

    @Test
    void publishesTemplateAndFindsEnabledAgentByServiceGroupAndToolName() {
        FuncAgentTemplate template = createTemplate();
        String serviceGroup = uniqueServiceGroup();

        PublishedAgentResponse response = publishedFuncAgentService.publish(publishRequest(
                template.getId(),
                serviceGroup,
                "summaryTool"
        ));

        PublishedFuncAgent found = publishedFuncAgentService.findEnabledByServiceGroupAndToolName(
                serviceGroup,
                "summaryTool"
        );

        assertThat(response.id()).isEqualTo(found.getId());
        assertThat(found.getTemplateId()).isEqualTo(template.getId());
        assertThat(found.getEnabled()).isTrue();
    }

    @Test
    void rejectsDuplicateServiceGroupAndToolName() {
        FuncAgentTemplate template = createTemplate();
        String serviceGroup = uniqueServiceGroup();

        publishedFuncAgentService.publish(publishRequest(template.getId(), serviceGroup, "duplicateTool"));

        assertThatThrownBy(() -> publishedFuncAgentService.publish(publishRequest(
                template.getId(),
                serviceGroup,
                "duplicateTool"
        )))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Published agent already exists");
    }

    @Test
    void disabledAgentCannotBeFoundAsExecutableTool() {
        FuncAgentTemplate template = createTemplate();
        String serviceGroup = uniqueServiceGroup();
        PublishedAgentResponse response = publishedFuncAgentService.publish(publishRequest(
                template.getId(),
                serviceGroup,
                "toggleTool"
        ));

        PublishedAgentResponse disabled = publishedFuncAgentService.setEnabled(
                response.id(),
                new SetPublishedAgentEnabledRequest(false)
        );

        assertThat(disabled.enabled()).isFalse();
        assertThatThrownBy(() -> publishedFuncAgentService.findEnabledByServiceGroupAndToolName(
                serviceGroup,
                "toggleTool"
        ))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Published agent not found");
    }

    @Test
    void rejectsInvalidParameterSchemaJson() {
        FuncAgentTemplate template = createTemplate();

        PublishAgentRequest request = new PublishAgentRequest(
                template.getId(),
                "invalidSchemaTool",
                uniqueServiceGroup(),
                "Invalid schema",
                "{not-json",
                true
        );

        assertThatThrownBy(() -> publishedFuncAgentService.publish(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("parameterSchemaJson must be valid JSON");
    }

    private PublishAgentRequest publishRequest(String templateId, String serviceGroup, String toolName) {
        return new PublishAgentRequest(
                templateId,
                toolName,
                serviceGroup,
                "Published service test agent",
                "{\"type\":\"object\",\"properties\":{\"input\":{\"type\":\"string\"}}}",
                true
        );
    }

    private FuncAgentTemplate createTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Publish Service Template " + UUID.randomUUID());
        template.setDescription("Template used by publish service tests");
        template.setOutputSpec("Markdown output");
        template.setMaxStepsPerAgent(2);

        FuncAgentStep step = new FuncAgentStep();
        step.setStepOrder(1);
        step.setAgentName("Publish Service Agent");
        step.setInstruction("Run published service test");
        step.setAllowedToolKeys(List.of("builtin.observationTool"));
        template.addStep(step);

        return templateRepository.save(template);
    }

    private String uniqueServiceGroup() {
        return "service" + UUID.randomUUID().toString().replace("-", "");
    }
}
