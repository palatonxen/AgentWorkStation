package com.example.agentworkstation.executor;

import com.example.agentworkstation.exception.BadRequestException;
import com.example.agentworkstation.exception.NotFoundException;
import com.example.agentworkstation.publish.PublishedFuncAgent;
import com.example.agentworkstation.publish.PublishedFuncAgentService;
import com.example.agentworkstation.recorder.AgentRun;
import com.example.agentworkstation.recorder.AgentRunRepository;
import com.example.agentworkstation.recorder.ExecutionRecorder;
import com.example.agentworkstation.runtime.ExecutionContextFactory;
import com.example.agentworkstation.runtime.InvocationSnapshot;
import com.example.agentworkstation.runtime.AgentExecutionContext;
import com.example.agentworkstation.runtime.RequestSource;
import com.example.agentworkstation.runtime.RunDepthPolicy;
import com.example.agentworkstation.template.FuncAgentTemplate;
import com.example.agentworkstation.template.FuncAgentTemplateRepository;
import com.example.agentworkstation.tooling.FuncAgentToolInput;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class ChildRunSubmissionService {

    private final PublishedFuncAgentService publishedFuncAgentService;
    private final FuncAgentTemplateRepository templateRepository;
    private final ExecutionContextFactory executionContextFactory;
    private final ExecutionRecorder executionRecorder;
    private final AgentRunRepository agentRunRepository;
    private final RunDepthPolicy runDepthPolicy;
    private final ObjectMapper objectMapper;

    public ChildRunSubmissionService(
            PublishedFuncAgentService publishedFuncAgentService,
            FuncAgentTemplateRepository templateRepository,
            ExecutionContextFactory executionContextFactory,
            ExecutionRecorder executionRecorder,
            AgentRunRepository agentRunRepository,
            RunDepthPolicy runDepthPolicy,
            ObjectMapper objectMapper
    ) {
        this.publishedFuncAgentService = publishedFuncAgentService;
        this.templateRepository = templateRepository;
        this.executionContextFactory = executionContextFactory;
        this.executionRecorder = executionRecorder;
        this.agentRunRepository = agentRunRepository;
        this.runDepthPolicy = runDepthPolicy;
        this.objectMapper = objectMapper;
    }

    public AgentRun submit(AgentExecutionContext parent, FuncAgentToolInput input, String toolCallId) {
        validateInput(input);
        AgentExecutionContext resolvedParent = enrichParentContext(parent);
        PublishedFuncAgent published = publishedFuncAgentService.findEnabledByServiceGroupAndToolName(
                input.serviceGroup(),
                input.toolName()
        );
        runDepthPolicy.assertAllowed(resolvedParent, published);

        FuncAgentTemplate template = templateRepository.findById(published.getTemplateId())
                .orElseThrow(() -> new NotFoundException("Template not found: " + published.getTemplateId()));
        validateInputParamsSerializable(input);

        AgentExecutionContext childContext = executionContextFactory.createChildContext(
                resolvedParent,
                new com.example.agentworkstation.runtime.ExecuteToolRequest(
                        RequestSource.INTERNAL_TOOL,
                        resolvedParent == null ? null : resolvedParent.getConversationId(),
                        resolvedParent == null ? null : resolvedParent.getUploadKey(),
                        input.input(),
                        input.inputParams()
                ),
                published,
                template,
                toolCallId
        );
        InvocationSnapshot snapshot = InvocationSnapshot.from(childContext);
        return executionRecorder.createPendingRun(snapshot, template, published);
    }

    private AgentExecutionContext enrichParentContext(AgentExecutionContext parent) {
        if (parent == null || !StringUtils.hasText(parent.getCurrentRunId())) {
            return parent;
        }
        AgentRun run = agentRunRepository.findById(parent.getCurrentRunId()).orElse(null);
        if (run == null) {
            return parent;
        }
        parent.setRunId(run.getId());
        parent.setRootRunId(run.getRootRunId());
        parent.setParentRunId(run.getParentRunId());
        parent.setCurrentRunId(run.getCurrentRunId());
        parent.setRunDepth(run.getRunDepth());
        parent.setServiceGroup(run.getServiceGroup());
        parent.setToolName(run.getToolName());
        parent.setPublishedAgentId(run.getPublishedAgentId());
        parent.setRequestSource(run.getRequestSource());
        parent.setConversationId(run.getConversationId());
        parent.setUploadKey(run.getUploadKey());
        return parent;
    }

    private void validateInput(FuncAgentToolInput input) {
        if (input == null) {
            throw new BadRequestException("Func-agent tool input is required");
        }
        if (!StringUtils.hasText(input.serviceGroup())) {
            throw new BadRequestException("serviceGroup is required");
        }
        if (!StringUtils.hasText(input.toolName())) {
            throw new BadRequestException("toolName is required");
        }
    }

    private void validateInputParamsSerializable(FuncAgentToolInput input) {
        if (input.inputParams() == null || input.inputParams().isEmpty()) {
            return;
        }
        try {
            objectMapper.writeValueAsString(input.inputParams());
        } catch (JsonProcessingException exception) {
            throw new BadRequestException("inputParams must be JSON serializable");
        }
    }
}
