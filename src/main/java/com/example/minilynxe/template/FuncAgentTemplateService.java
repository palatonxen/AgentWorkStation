package com.example.minilynxe.template;

import com.example.minilynxe.exception.BadRequestException;
import com.example.minilynxe.exception.NotFoundException;
import com.example.minilynxe.template.dto.CreateTemplateRequest;
import com.example.minilynxe.template.dto.StepRequest;
import com.example.minilynxe.template.dto.StepResponse;
import com.example.minilynxe.template.dto.TemplateDetailResponse;
import com.example.minilynxe.template.dto.TemplateResponse;
import com.example.minilynxe.tool.ToolRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class FuncAgentTemplateService {

    private final FuncAgentTemplateRepository templateRepository;
    private final ToolRegistry toolRegistry;

    public FuncAgentTemplateService(FuncAgentTemplateRepository templateRepository, ToolRegistry toolRegistry) {
        this.templateRepository = templateRepository;
        this.toolRegistry = toolRegistry;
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
                List.copyOf(step.getAllowedToolKeys())
        );
    }
}
