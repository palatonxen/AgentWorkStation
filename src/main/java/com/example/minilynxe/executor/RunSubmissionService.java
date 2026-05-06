package com.example.minilynxe.executor;

import com.example.minilynxe.exception.BadRequestException;
import com.example.minilynxe.exception.NotFoundException;
import com.example.minilynxe.executor.dto.ExecuteToolRequest;
import com.example.minilynxe.publish.PublishedFuncAgent;
import com.example.minilynxe.publish.PublishedFuncAgentService;
import com.example.minilynxe.recorder.AgentRun;
import com.example.minilynxe.recorder.ExecutionRecorder;
import com.example.minilynxe.runtime.ExecutionContextFactory;
import com.example.minilynxe.runtime.InvocationSnapshot;
import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.template.FuncAgentTemplate;
import com.example.minilynxe.template.FuncAgentTemplateRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class RunSubmissionService {

    private final PublishedFuncAgentService publishedFuncAgentService;
    private final FuncAgentTemplateRepository templateRepository;
    private final ExecutionContextFactory executionContextFactory;
    private final ExecutionRecorder executionRecorder;
    private final ObjectMapper objectMapper;

    public RunSubmissionService(
            PublishedFuncAgentService publishedFuncAgentService,
            FuncAgentTemplateRepository templateRepository,
            ExecutionContextFactory executionContextFactory,
            ExecutionRecorder executionRecorder,
            ObjectMapper objectMapper
    ) {
        this.publishedFuncAgentService = publishedFuncAgentService;
        this.templateRepository = templateRepository;
        this.executionContextFactory = executionContextFactory;
        this.executionRecorder = executionRecorder;
        this.objectMapper = objectMapper;
    }

    public AgentRun submit(ExecuteToolRequest request) {
        validateRequest(request);
        PublishedFuncAgent published = publishedFuncAgentService.findEnabledByServiceGroupAndToolName(
                request.serviceGroup(),
                request.toolName()
        );
        FuncAgentTemplate template = templateRepository.findById(published.getTemplateId())
                .orElseThrow(() -> new NotFoundException("Template not found: " + published.getTemplateId()));

        validateInputParamsSerializable(request);
        MiniExecutionContext context = executionContextFactory.createRootContext(
                toRuntimeRequest(request),
                published,
                template
        );
        InvocationSnapshot snapshot = InvocationSnapshot.from(context);
        return executionRecorder.createPendingRun(snapshot, template, published);
    }

    private void validateRequest(ExecuteToolRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }
        if (!StringUtils.hasText(request.serviceGroup())) {
            throw new BadRequestException("serviceGroup is required");
        }
        if (!StringUtils.hasText(request.toolName())) {
            throw new BadRequestException("toolName is required");
        }
    }

    private com.example.minilynxe.runtime.ExecuteToolRequest toRuntimeRequest(ExecuteToolRequest request) {
        return new com.example.minilynxe.runtime.ExecuteToolRequest(
                request.requestSource(),
                request.conversationId(),
                request.uploadKey(),
                request.input(),
                request.inputParams()
        );
    }

    private void validateInputParamsSerializable(ExecuteToolRequest request) {
        if (request.inputParams() == null || request.inputParams().isEmpty()) {
            return;
        }
        try {
            objectMapper.writeValueAsString(request.inputParams());
        } catch (JsonProcessingException exception) {
            throw new BadRequestException("inputParams must be JSON serializable");
        }
    }
}
