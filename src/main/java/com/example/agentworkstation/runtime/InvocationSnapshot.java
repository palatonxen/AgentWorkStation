package com.example.agentworkstation.runtime;

import java.util.LinkedHashMap;
import java.util.Map;

public record InvocationSnapshot(
        String runId,
        String rootRunId,
        String parentRunId,
        String currentRunId,
        Integer runDepth,
        RequestSource requestSource,
        String conversationId,
        String uploadKey,
        String userInput,
        Map<String, Object> inputParams,
        String templateId,
        String templateName,
        String publishedAgentId,
        String serviceGroup,
        String toolName,
        String toolCallId
) {

    public InvocationSnapshot {
        inputParams = inputParams == null ? Map.of() : new LinkedHashMap<>(inputParams);
    }

    public static InvocationSnapshot from(AgentExecutionContext context) {
        if (context == null) {
            return new InvocationSnapshot(
                    null,
                    null,
                    null,
                    null,
                    0,
                    null,
                    null,
                    null,
                    null,
                    Map.of(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null
            );
        }
        return new InvocationSnapshot(
                context.getRunId(),
                context.getRootRunId(),
                context.getParentRunId(),
                context.getCurrentRunId(),
                context.getRunDepth(),
                context.getRequestSource(),
                context.getConversationId(),
                context.getUploadKey(),
                context.getUserInput(),
                context.getInputParams(),
                context.getTemplateId(),
                context.getTemplateName(),
                context.getPublishedAgentId(),
                context.getServiceGroup(),
                context.getToolName(),
                context.getToolCallId()
        );
    }

    public AgentExecutionContext toExecutionContext() {
        AgentExecutionContext context = new AgentExecutionContext();
        context.setRunId(runId);
        context.setRootRunId(rootRunId);
        context.setParentRunId(parentRunId);
        context.setCurrentRunId(currentRunId);
        context.setRunDepth(runDepth);
        context.setRequestSource(requestSource);
        context.setConversationId(conversationId);
        context.setUploadKey(uploadKey);
        context.setUserInput(userInput);
        context.setInputParams(inputParams);
        context.setTemplateId(templateId);
        context.setTemplateName(templateName);
        context.setPublishedAgentId(publishedAgentId);
        context.setServiceGroup(serviceGroup);
        context.setToolName(toolName);
        context.setToolCallId(toolCallId);
        return context;
    }
}
