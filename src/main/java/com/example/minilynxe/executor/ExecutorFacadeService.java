package com.example.minilynxe.executor;

import com.example.minilynxe.exception.BadRequestException;
import com.example.minilynxe.exception.NotFoundException;
import com.example.minilynxe.executor.dto.ExecuteToolRequest;
import com.example.minilynxe.executor.dto.RunResultResponse;
import com.example.minilynxe.executor.dto.RunSubmitResponse;
import com.example.minilynxe.publish.PublishedFuncAgent;
import com.example.minilynxe.publish.PublishedFuncAgentService;
import com.example.minilynxe.recorder.AgentRun;
import com.example.minilynxe.recorder.ExecutionRecorder;
import com.example.minilynxe.recorder.RunRecordContext;
import com.example.minilynxe.runtime.ExecutionContextFactory;
import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.template.FuncAgentTemplate;
import com.example.minilynxe.template.FuncAgentTemplateRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class ExecutorFacadeService {

    private final PublishedFuncAgentService publishedFuncAgentService;
    private final FuncAgentTemplateRepository templateRepository;
    private final ExecutionContextFactory executionContextFactory;
    private final ExecutionRecorder executionRecorder;
    private final AsyncRunExecutor asyncRunExecutor;
    private final SyncRunExecutor syncRunExecutor;
    private final ObjectMapper objectMapper;

    public ExecutorFacadeService(
            PublishedFuncAgentService publishedFuncAgentService,
            FuncAgentTemplateRepository templateRepository,
            ExecutionContextFactory executionContextFactory,
            ExecutionRecorder executionRecorder,
            AsyncRunExecutor asyncRunExecutor,
            SyncRunExecutor syncRunExecutor,
            ObjectMapper objectMapper
    ) {
        this.publishedFuncAgentService = publishedFuncAgentService;
        this.templateRepository = templateRepository;
        this.executionContextFactory = executionContextFactory;
        this.executionRecorder = executionRecorder;
        this.asyncRunExecutor = asyncRunExecutor;
        this.syncRunExecutor = syncRunExecutor;
        this.objectMapper = objectMapper;
    }

    public RunSubmitResponse executeByToolNameAsync(ExecuteToolRequest request) {
        AgentRun run = createPendingRun(request);
        asyncRunExecutor.execute(run.getId());
        return new RunSubmitResponse(
                run.getId(),
                run.getRootRunId(),
                run.getStatus(),
                "Run submitted"
        );
    }

    public RunResultResponse executeByToolNameSync(ExecuteToolRequest request) {
        AgentRun run = createPendingRun(request);
        AgentRun completedRun = syncRunExecutor.execute(run.getId());
        return toResultResponse(completedRun);
    }

    private AgentRun createPendingRun(ExecuteToolRequest request) {
        validateRequest(request);
        PublishedFuncAgent published = publishedFuncAgentService.findEnabledByServiceGroupAndToolName(
                request.serviceGroup(),
                request.toolName()
        );
        FuncAgentTemplate template = templateRepository.findById(published.getTemplateId())
                .orElseThrow(() -> new NotFoundException("Template not found: " + published.getTemplateId()));

        MiniExecutionContext context = executionContextFactory.createRootContext(
                toRuntimeRequest(request),
                published,
                template
        );

        String inputParamsJson = writeInputParamsJson(request);
        return executionRecorder.createPendingRun(
                new RunRecordContext(
                        context.getRootRunId(),
                        context.getParentRunId(),
                        context.getCurrentRunId(),
                        context.getRunDepth(),
                        context.getUserInput(),
                        inputParamsJson,
                        context.getUserInput()
                ),
                template,
                published
        );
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

    private String writeInputParamsJson(ExecuteToolRequest request) {
        if (request.inputParams() == null || request.inputParams().isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(request.inputParams());
        } catch (JsonProcessingException exception) {
            throw new BadRequestException("inputParams must be JSON serializable");
        }
    }

    private RunResultResponse toResultResponse(AgentRun run) {
        return new RunResultResponse(
                run.getId(),
                run.getStatus(),
                run.getFinalResult(),
                run.getErrorMessage()
        );
    }
}
