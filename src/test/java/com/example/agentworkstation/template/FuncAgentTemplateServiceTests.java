package com.example.agentworkstation.template;

import com.example.agentworkstation.exception.BadRequestException;
import com.example.agentworkstation.exception.NotFoundException;
import com.example.agentworkstation.template.dto.CreateTemplateRequest;
import com.example.agentworkstation.template.dto.StepRequest;
import com.example.agentworkstation.template.dto.TemplateDetailResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class FuncAgentTemplateServiceTests {

    @Autowired
    private FuncAgentTemplateService templateService;

    @Autowired
    private FuncAgentTemplateRepository templateRepository;

    @Test
    void createsAndQueriesTemplateWithOrderedSteps() {
        TemplateDetailResponse created = templateService.create(templateRequest("Service Template"));

        assertThat(created.id()).isNotBlank();
        assertThat(created.name()).startsWith("Service Template");
        assertThat(created.maxStepsPerAgent()).isEqualTo(2);
        assertThat(created.steps())
                .extracting(step -> step.stepOrder())
                .containsExactly(1, 2);

        TemplateDetailResponse queried = templateService.get(created.id());

        assertThat(queried.id()).isEqualTo(created.id());
        assertThat(queried.steps().get(0).agentName()).isEqualTo("First Service Agent");
        assertThat(queried.steps().get(1).allowedToolKeys()).containsExactly("builtin.calculatorTool");
        assertThat(queried.steps().get(1).requiredToolKeys()).containsExactly("builtin.calculatorTool");
        assertThat(queried.steps().get(1).toolChoicePolicy()).isEqualTo("REQUIRED_ALL");
    }

    @Test
    void deletesTemplateAndRejectsLaterLookup() {
        TemplateDetailResponse created = templateService.create(templateRequest("Delete Service Template"));

        templateService.delete(created.id());

        assertThat(templateRepository.existsById(created.id())).isFalse();
        assertThatThrownBy(() -> templateService.get(created.id()))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Template not found");
    }

    @Test
    void rejectsDuplicateStepOrder() {
        CreateTemplateRequest request = new CreateTemplateRequest(
                "Duplicate Step Template " + UUID.randomUUID(),
                "Duplicate step order should fail",
                "Output",
                2,
                List.of(
                        step(1, "First Agent", "First instruction", List.of("builtin.observationTool")),
                        step(1, "Second Agent", "Second instruction", List.of("builtin.calculatorTool"))
                )
        );

        assertThatThrownBy(() -> templateService.create(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Duplicate stepOrder: 1");
    }

    @Test
    void rejectsEmptySteps() {
        CreateTemplateRequest request = new CreateTemplateRequest(
                "Empty Steps Template " + UUID.randomUUID(),
                "No steps",
                "Output",
                2,
                List.of()
        );

        assertThatThrownBy(() -> templateService.create(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Template steps are required");
    }

    private CreateTemplateRequest templateRequest(String namePrefix) {
        return new CreateTemplateRequest(
                namePrefix + " " + UUID.randomUUID(),
                "Template service test",
                "Service output",
                2,
                List.of(
                        step(2, "Second Service Agent", "Calculate something", List.of("builtin.calculatorTool"),
                                List.of("builtin.calculatorTool"), "REQUIRED_ALL"),
                        step(1, "First Service Agent", "Observe input", List.of("builtin.observationTool"))
                )
        );
    }

    private StepRequest step(
            int stepOrder,
            String agentName,
            String instruction,
            List<String> allowedToolKeys
    ) {
        return new StepRequest(
                stepOrder,
                agentName,
                instruction,
                "qwen-plus",
                "Expected output",
                allowedToolKeys,
                List.of(),
                "AUTO",
                null
        );
    }

    private StepRequest step(
            int stepOrder,
            String agentName,
            String instruction,
            List<String> allowedToolKeys,
            List<String> requiredToolKeys,
            String toolChoicePolicy
    ) {
        return new StepRequest(
                stepOrder,
                agentName,
                instruction,
                "qwen-plus",
                "Expected output",
                allowedToolKeys,
                requiredToolKeys,
                toolChoicePolicy,
                "{\"type\":\"text\"}"
        );
    }
}
