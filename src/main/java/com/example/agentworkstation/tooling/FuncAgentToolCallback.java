package com.example.agentworkstation.tooling;

import com.example.agentworkstation.executor.ChildRunSubmissionService;
import com.example.agentworkstation.executor.GraphRunExecutor;
import com.example.agentworkstation.recorder.AgentRun;
import com.example.agentworkstation.recorder.ExecutionRecorder;
import com.example.agentworkstation.recorder.RunStatus;
import com.example.agentworkstation.runtime.AgentExecutionContext;
import com.example.agentworkstation.runtime.RequestSource;
import com.example.agentworkstation.tool.ToolContextKeys;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Map;

@Component
public class FuncAgentToolCallback implements ToolCallback {

    public static final String TOOL_KEY = "builtin.callFuncAgentTool";
    public static final String MODEL_TOOL_NAME = "callFuncAgentTool";

    private final ChildRunSubmissionService childRunSubmissionService;
    private final ObjectProvider<GraphRunExecutor> graphRunExecutorProvider;
    private final ExecutionRecorder executionRecorder;
    private final ObjectMapper objectMapper;

    public FuncAgentToolCallback(
            ChildRunSubmissionService childRunSubmissionService,
            ObjectProvider<GraphRunExecutor> graphRunExecutorProvider,
            ExecutionRecorder executionRecorder,
            ObjectMapper objectMapper
    ) {
        this.childRunSubmissionService = childRunSubmissionService;
        this.graphRunExecutorProvider = graphRunExecutorProvider;
        this.executionRecorder = executionRecorder;
        this.objectMapper = objectMapper;
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return DefaultToolDefinition.builder()
                .name(MODEL_TOOL_NAME)
                .description("Call a published Func-Agent by serviceGroup and toolName, returning the child run result.")
                .inputSchema("""
                        {
                          "type": "object",
                          "properties": {
                            "serviceGroup": {"type": "string"},
                            "toolName": {"type": "string"},
                            "input": {"type": "string"},
                            "inputParams": {"type": "object"}
                          },
                          "required": ["serviceGroup", "toolName", "input"]
                        }
                        """)
                .build();
    }

    @Override
    public ToolMetadata getToolMetadata() {
        return ToolMetadata.builder().build();
    }

    @Override
    public String call(String toolInput) {
        return call(toolInput, null);
    }

    @Override
    public String call(String toolInput, ToolContext toolContext) {
        FuncAgentToolInput input = readInput(toolInput);
        AgentExecutionContext parentContext = parentContext(toolContext);
        String toolCallRecordId = contextValue(toolContext, ToolContextKeys.TOOL_CALL_RECORD_ID);

        // 已发布 Func-Agent 被当作工具调用时，会先创建 child run，并继承 rootRunId/runDepth。
        AgentRun childRun = childRunSubmissionService.submit(parentContext, input, toolCallRecordId);
        if (StringUtils.hasText(toolCallRecordId)) {
            executionRecorder.attachChildRun(toolCallRecordId, childRun.getId());
        }

        // 子 Agent 仍然走同一个 GraphRunExecutor，因此父子调用和普通执行的运行语义一致。
        AgentRun completedChildRun = graphRunExecutorProvider.getObject().execute(childRun.getId());
        FuncAgentToolResult result = new FuncAgentToolResult(
                completedChildRun.getId(),
                completedChildRun.getStatus().name(),
                completedChildRun.getFinalResult(),
                completedChildRun.getErrorMessage()
        );
        if (completedChildRun.getStatus() != RunStatus.COMPLETED) {
            throw new IllegalStateException("Child func-agent run failed: "
                    + (StringUtils.hasText(completedChildRun.getErrorMessage())
                    ? completedChildRun.getErrorMessage()
                    : completedChildRun.getStatus().name()));
        }
        return writeJson(result);
    }

    private FuncAgentToolInput readInput(String toolInput) {
        try {
            return objectMapper.readValue(toolInput, FuncAgentToolInput.class);
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid callFuncAgentTool input", exception);
        }
    }

    private AgentExecutionContext parentContext(ToolContext toolContext) {
        AgentExecutionContext context = new AgentExecutionContext();
        context.setRunId(contextValue(toolContext, ToolContextKeys.RUN_ID));
        context.setRootRunId(contextValue(toolContext, ToolContextKeys.ROOT_RUN_ID));
        context.setParentRunId(contextValue(toolContext, ToolContextKeys.PARENT_RUN_ID));
        context.setCurrentRunId(contextValue(toolContext, ToolContextKeys.CURRENT_RUN_ID));
        context.setRunDepth(contextInt(toolContext, ToolContextKeys.RUN_DEPTH));
        context.setRequestSource(requestSource(contextValue(toolContext, ToolContextKeys.REQUEST_SOURCE)));
        context.setConversationId(contextValue(toolContext, ToolContextKeys.CONVERSATION_ID));
        context.setUploadKey(contextValue(toolContext, ToolContextKeys.UPLOAD_KEY));
        context.setPublishedAgentId(contextValue(toolContext, ToolContextKeys.PUBLISHED_AGENT_ID));
        return context;
    }

    private RequestSource requestSource(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return RequestSource.valueOf(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private Integer contextInt(ToolContext toolContext, String key) {
        String value = contextValue(toolContext, key);
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String contextValue(ToolContext toolContext, String key) {
        if (toolContext == null || toolContext.getContext() == null) {
            return null;
        }
        Object value = toolContext.getContext().get(key);
        return value == null ? null : String.valueOf(value);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            return "{}";
        }
    }
}
