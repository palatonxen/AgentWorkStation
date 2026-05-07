package com.example.agentworkstation.template;

import com.example.agentworkstation.exception.BadRequestException;
import com.example.agentworkstation.exception.NotFoundException;
import com.example.agentworkstation.template.dto.CreateTemplateRequest;
import com.example.agentworkstation.template.dto.StepRequest;
import com.example.agentworkstation.template.dto.StepResponse;
import com.example.agentworkstation.template.dto.TemplateDetailResponse;
import com.example.agentworkstation.template.dto.TemplateResponse;
import com.example.agentworkstation.tool.TerminateTools;
import com.example.agentworkstation.tool.ToolRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class FuncAgentTemplateService {

    private final FuncAgentTemplateRepository templateRepository;
    private final ToolRegistry toolRegistry;
    private final ObjectMapper objectMapper;

    public FuncAgentTemplateService(
            FuncAgentTemplateRepository templateRepository,
            ToolRegistry toolRegistry,
            ObjectMapper objectMapper
    ) {
        this.templateRepository = templateRepository;
        this.toolRegistry = toolRegistry;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public TemplateDetailResponse create(CreateTemplateRequest request) {
        validateCreateRequest(request);

        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName(request.name().trim());
        template.setDescription(request.description());
        template.setOutputSpec(request.outputSpec());
        template.setMaxStepsPerAgent(request.maxStepsPerAgent() == null ? 3 : request.maxStepsPerAgent());

        request.steps().stream()
                .sorted(Comparator.comparing(StepRequest::stepOrder))
                .map(this::toStep)
                .forEach(template::addStep);

        return toDetailResponse(templateRepository.save(template));
    }

    @Transactional(readOnly = true)
    public List<TemplateResponse> list() {
        return templateRepository.findAll().stream()
                .sorted(Comparator.comparing(FuncAgentTemplate::getCreatedAt).reversed())
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TemplateDetailResponse get(String id) {
        return toDetailResponse(findById(id));
    }

    @Transactional
    public void delete(String id) {
        FuncAgentTemplate template = findById(id);
        templateRepository.delete(template);
    }

    private FuncAgentTemplate findById(String id) {
        return templateRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Template not found: " + id));
    }

    private void validateCreateRequest(CreateTemplateRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }
        if (!StringUtils.hasText(request.name())) {
            throw new BadRequestException("Template name is required");
        }
        if (request.steps() == null || request.steps().isEmpty()) {
            throw new BadRequestException("Template steps are required");
        }
        if (request.maxStepsPerAgent() != null && request.maxStepsPerAgent() < 1) {
            throw new BadRequestException("maxStepsPerAgent must be greater than 0");
        }

        Set<Integer> stepOrders = new HashSet<>();
        for (StepRequest step : request.steps()) {
            if (step == null) {
                throw new BadRequestException("Step must not be null");
            }
            if (step.stepOrder() == null) {
                throw new BadRequestException("Step order is required");
            }
            if (!stepOrders.add(step.stepOrder())) {
                throw new BadRequestException("Duplicate stepOrder: " + step.stepOrder());
            }
            if (!StringUtils.hasText(step.agentName())) {
                throw new BadRequestException("Step agentName is required");
            }
            if (!StringUtils.hasText(step.instruction())) {
                throw new BadRequestException("Step instruction is required");
            }
            toolRegistry.validateAllowedToolKeys(step.allowedToolKeys());
            toolRegistry.validateAllowedToolKeys(step.requiredToolKeys());
            validateToolPolicy(step);
            validateOutputContractJson(step.outputContractJson());
        }
    }

    private FuncAgentStep toStep(StepRequest request) {
        FuncAgentStep step = new FuncAgentStep();
        step.setStepOrder(request.stepOrder());
        step.setAgentName(request.agentName().trim());
        step.setInstruction(request.instruction().trim());
        step.setModelName(request.modelName());
        step.setExpectedOutput(request.expectedOutput());
        step.setAllowedToolKeys(request.allowedToolKeys());
        step.setRequiredToolKeys(request.requiredToolKeys());
        step.setToolChoicePolicy(parseToolChoicePolicy(request.toolChoicePolicy()));
        step.setOutputContractJson(trimToNull(request.outputContractJson()));
        return step;
    }

    private TemplateResponse toResponse(FuncAgentTemplate template) {
        return new TemplateResponse(
                template.getId(),
                template.getName(),
                template.getDescription(),
                template.getOutputSpec(),
                template.getMaxStepsPerAgent(),
                template.getSteps().size(),
                template.getCreatedAt(),
                template.getUpdatedAt()
        );
    }

    private TemplateDetailResponse toDetailResponse(FuncAgentTemplate template) {
        List<StepResponse> steps = template.getSteps().stream()
                .sorted(Comparator.comparing(FuncAgentStep::getStepOrder))
                .map(this::toStepResponse)
                .toList();

        return new TemplateDetailResponse(
                template.getId(),
                template.getName(),
                template.getDescription(),
                template.getOutputSpec(),
                template.getMaxStepsPerAgent(),
                steps,
                template.getCreatedAt(),
                template.getUpdatedAt()
        );
    }

    private StepResponse toStepResponse(FuncAgentStep step) {
        return new StepResponse(
                step.getId(),
                step.getStepOrder(),
                step.getAgentName(),
                step.getInstruction(),
                step.getModelName(),
                step.getExpectedOutput(),
                List.copyOf(step.getAllowedToolKeys()),
                List.copyOf(step.getRequiredToolKeys()),
                step.getToolChoicePolicy().name(),
                step.getOutputContractJson()
        );
    }

    private void validateToolPolicy(StepRequest step) {
        ToolChoicePolicy policy = parseToolChoicePolicy(step.toolChoicePolicy());
        List<String> allowedToolKeys = distinct(step.allowedToolKeys());
        List<String> requiredToolKeys = distinct(step.requiredToolKeys());

        if (!allowedToolKeys.containsAll(requiredToolKeys)) {
            throw new BadRequestException("requiredToolKeys must be included in allowedToolKeys");
        }

        if (policy == ToolChoicePolicy.FORBIDDEN) {
            if (!allowedToolKeys.isEmpty() || !requiredToolKeys.isEmpty()) {
                throw new BadRequestException("FORBIDDEN steps must not declare allowedToolKeys or requiredToolKeys");
            }
            return;
        }

        if ((policy == ToolChoicePolicy.REQUIRED_ANY || policy == ToolChoicePolicy.REQUIRED_ALL)
                && requiredToolKeys.isEmpty()) {
            throw new BadRequestException(policy.name() + " requires requiredToolKeys");
        }

        if (policy == ToolChoicePolicy.TERMINATE_REQUIRED
                && !allowedToolKeys.contains(TerminateTools.TOOL_KEY)) {
            throw new BadRequestException("TERMINATE_REQUIRED requires allowedToolKeys to include "
                    + TerminateTools.TOOL_KEY);
        }
    }

    private ToolChoicePolicy parseToolChoicePolicy(String value) {
        if (!StringUtils.hasText(value)) {
            return ToolChoicePolicy.AUTO;
        }
        try {
            return ToolChoicePolicy.valueOf(value.trim());
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("Unknown toolChoicePolicy: " + value);
        }
    }

    private void validateOutputContractJson(String outputContractJson) {
        if (!StringUtils.hasText(outputContractJson)) {
            return;
        }
        try {
            objectMapper.readTree(outputContractJson);
        } catch (Exception exception) {
            throw new BadRequestException("outputContractJson must be valid JSON");
        }
    }

    private List<String> distinct(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        return new LinkedHashSet<>(values).stream().toList();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
