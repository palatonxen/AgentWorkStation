package com.example.minilynxe.runtime;

import com.example.minilynxe.publish.PublishedFuncAgent;
import com.example.minilynxe.template.FuncAgentTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

@Component
public class ExecutionContextFactory {

    public MiniExecutionContext createRootContext(
            ExecuteToolRequest request,
            PublishedFuncAgent published,
            FuncAgentTemplate template
    ) {
        String runId = UUID.randomUUID().toString();

        MiniExecutionContext context = baseContext(runId, request, published, template);
        context.setRootRunId(runId);
        context.setParentRunId(null);
        context.setCurrentRunId(runId);
        context.setRunDepth(0);
        context.setRequestSource(request == null || request.requestSource() == null
                ? RequestSource.HTTP_REQUEST
                : request.requestSource());
        return context;
    }

    public MiniExecutionContext createChildContext(
            MiniExecutionContext parent,
            ExecuteToolRequest request,
            PublishedFuncAgent published,
            FuncAgentTemplate template,
            String toolCallId
    ) {
        String runId = UUID.randomUUID().toString();

        MiniExecutionContext context = baseContext(runId, request, published, template);
        context.setRootRunId(parent == null ? runId : parent.getRootRunId());
        context.setParentRunId(parent == null ? null : parent.getCurrentRunId());
        context.setCurrentRunId(runId);
        context.setToolCallId(toolCallId);
        context.setRunDepth(parent == null || parent.getRunDepth() == null ? 1 : parent.getRunDepth() + 1);
        context.setRequestSource(request == null || request.requestSource() == null
                ? RequestSource.INTERNAL_TOOL
                : request.requestSource());
        if (request == null && parent != null) {
            context.setConversationId(parent.getConversationId());
            context.setUploadKey(parent.getUploadKey());
        }
        return context;
    }

    private MiniExecutionContext baseContext(
            String runId,
            ExecuteToolRequest request,
            PublishedFuncAgent published,
            FuncAgentTemplate template
    ) {
        MiniExecutionContext context = new MiniExecutionContext();
        context.setRunId(runId);
        context.setTemplateId(template == null ? null : template.getId());
        context.setTemplateName(template == null ? null : template.getName());
        context.setPublishedAgentId(published == null ? null : published.getId());
        context.setServiceGroup(published == null ? null : published.getServiceGroup());
        context.setToolName(published == null ? null : published.getToolName());
        context.setConversationId(request == null ? null : request.conversationId());
        context.setUploadKey(request == null ? null : request.uploadKey());
        context.setUserInput(request == null ? null : request.userInput());
        context.setInputParams(request == null ? Map.of() : request.inputParams());
        context.setVariables(Map.of());
        context.setPreviousStepResults(Map.of());
        context.setFinished(false);
        context.setFinalResult(null);
        return context;
    }
}
