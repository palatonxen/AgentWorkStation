package com.example.minilynxe.agent;

import com.example.minilynxe.exception.ToolNotAllowedException;
import com.example.minilynxe.exception.ToolNotFoundException;
import com.example.minilynxe.orchestration.ExecutionSignalService;
import com.example.minilynxe.recorder.AgentRun;
import com.example.minilynxe.recorder.ExecutionRecorder;
import com.example.minilynxe.recorder.StepRunRecord;
import com.example.minilynxe.recorder.ThinkActRecord;
import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.template.FuncAgentStep;
import com.example.minilynxe.tool.CalculatorTools;
import com.example.minilynxe.tool.JsonTools;
import com.example.minilynxe.tool.MarkdownTools;
import com.example.minilynxe.tool.MockMcpTools;
import com.example.minilynxe.tool.ObservationTools;
import com.example.minilynxe.tool.TerminateTools;
import com.example.minilynxe.tool.ToolContextKeys;
import com.example.minilynxe.tool.ToolDescriptor;
import com.example.minilynxe.tool.ToolRegistry;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Legacy dispatcher for JSON-derived tool-call requests.
 * New runtime code must register tools as Spring AI ToolCallback instances and
 * record calls around ToolCallingManager execution.
 */
@Component
@Deprecated(since = "0.2.0", forRemoval = true)
public class ToolCallDispatcher {

    private final ToolRegistry toolRegistry;
    private final ExecutionRecorder executionRecorder;
    private final ExecutionSignalService signalService;
    private final ObservationTools observationTools;
    private final MarkdownTools markdownTools;
    private final JsonTools jsonTools;
    private final CalculatorTools calculatorTools;
    private final TerminateTools terminateTools;
    private final MockMcpTools mockMcpTools;
    private final ObjectMapper objectMapper;

    public ToolCallDispatcher(
            ToolRegistry toolRegistry,
            ExecutionRecorder executionRecorder,
            ExecutionSignalService signalService,
            ObservationTools observationTools,
            MarkdownTools markdownTools,
            JsonTools jsonTools,
            CalculatorTools calculatorTools,
            TerminateTools terminateTools,
            MockMcpTools mockMcpTools,
            ObjectMapper objectMapper
    ) {
        this.toolRegistry = toolRegistry;
        this.executionRecorder = executionRecorder;
        this.signalService = signalService;
        this.observationTools = observationTools;
        this.markdownTools = markdownTools;
        this.jsonTools = jsonTools;
        this.calculatorTools = calculatorTools;
        this.terminateTools = terminateTools;
        this.mockMcpTools = mockMcpTools;
        this.objectMapper = objectMapper;
    }

    public ToolDispatchResult dispatch(
            MiniExecutionContext context,
            FuncAgentStep step,
            StepRunRecord stepRun,
            ThinkActRecord thinkAct,
            ToolCallRequest toolCall
    ) {
        String toolKey = toolCall.toolKey();
        String argumentsJson = writeJson(toolCall.arguments());

        if (!toolRegistry.isAllowed(toolKey, step.getAllowedToolKeys())) {
            String errorMessage = "Tool is not allowed in current step: " + toolKey;
            recordFailedToolCall(context, stepRun, thinkAct, toolKey, argumentsJson, errorMessage, false);
            return ToolDispatchResult.failed(new ToolNotAllowedException(errorMessage).getMessage());
        }

        ToolDescriptor descriptor = toolRegistry.getDescriptor(toolKey);
        try {
            ToolContext toolContext = buildToolContext(context, stepRun, thinkAct, descriptor);
            String result = executeTool(toolKey, toolCall.arguments(), toolContext);
            String resultJson = writeJson(Map.of("result", result));
            executionRecorder.recordToolCall(
                    runRef(context),
                    stepRun,
                    thinkAct,
                    toolKey,
                    descriptor.serviceGroup(),
                    descriptor.toolName(),
                    argumentsJson,
                    resultJson,
                    descriptor.terminable()
            );

            if (descriptor.terminable()) {
                context.setFinished(true);
                context.setFinalResult(result);
                signalService.markFinished(context.getRunId(), result);
                return ToolDispatchResult.success(result, true, result);
            }

            return ToolDispatchResult.success(result, false, null);
        } catch (Exception exception) {
            String errorMessage = exception.getMessage() == null ? "Tool call failed" : exception.getMessage();
            recordFailedToolCall(context, stepRun, thinkAct, toolKey, argumentsJson, errorMessage, descriptor.terminable());
            return ToolDispatchResult.failed(errorMessage);
        }
    }

    private String executeTool(String toolKey, Map<String, Object> arguments, ToolContext toolContext) {
        Map<String, Object> safeArguments = arguments == null ? Map.of() : arguments;
        return switch (toolKey) {
            case ObservationTools.TOOL_KEY -> observationTools.observationTool(
                    stringArg(safeArguments, "observation"),
                    toolContext
            );
            case MarkdownTools.TOOL_KEY -> markdownTools.markdownTool(
                    stringArg(safeArguments, "title"),
                    stringArg(safeArguments, "content"),
                    toolContext
            );
            case JsonTools.TOOL_KEY -> jsonTools.extractJsonTool(stringArg(safeArguments, "text"), toolContext);
            case CalculatorTools.TOOL_KEY -> calculatorTools.calculatorTool(
                    stringArg(safeArguments, "expression"),
                    toolContext
            );
            case TerminateTools.TOOL_KEY -> terminateTools.terminateTool(
                    firstTextArg(safeArguments, "finalAnswer", "answer", "result", "content"),
                    toolContext
            );
            case MockMcpTools.TOOL_KEY -> mockMcpTools.searchTool(stringArg(safeArguments, "query"), toolContext);
            default -> throw new ToolNotFoundException("Unknown toolKey: " + toolKey);
        };
    }

    private ToolContext buildToolContext(
            MiniExecutionContext context,
            StepRunRecord stepRun,
            ThinkActRecord thinkAct,
            ToolDescriptor descriptor
    ) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put(ToolContextKeys.RUN_ID, context.getRunId());
        values.put(ToolContextKeys.ROOT_RUN_ID, context.getRootRunId());
        values.put(ToolContextKeys.STEP_RUN_ID, stepRun.getId());
        values.put(ToolContextKeys.THINK_ACT_RECORD_ID, thinkAct.getId());
        values.put(ToolContextKeys.SERVICE_GROUP, descriptor.serviceGroup());
        values.put(ToolContextKeys.TOOL_NAME, descriptor.toolName());
        values.put(ToolContextKeys.REQUEST_SOURCE, context.getRequestSource() == null
                ? null
                : context.getRequestSource().name());
        return new ToolContext(values);
    }

    private void recordFailedToolCall(
            MiniExecutionContext context,
            StepRunRecord stepRun,
            ThinkActRecord thinkAct,
            String toolKey,
            String argumentsJson,
            String errorMessage,
            boolean terminable
    ) {
        String serviceGroup = "unknown";
        String toolName = toolKey;
        if (toolRegistry.exists(toolKey)) {
            ToolDescriptor descriptor = toolRegistry.getDescriptor(toolKey);
            serviceGroup = descriptor.serviceGroup();
            toolName = descriptor.toolName();
            terminable = descriptor.terminable();
        }
        executionRecorder.failToolCall(
                runRef(context),
                stepRun,
                thinkAct,
                toolKey,
                serviceGroup,
                toolName,
                argumentsJson,
                errorMessage,
                terminable
        );
    }

    private AgentRun runRef(MiniExecutionContext context) {
        AgentRun run = new AgentRun();
        run.setId(context.getRunId());
        return run;
    }

    private String stringArg(Map<String, Object> arguments, String key) {
        Object value = arguments.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private String firstTextArg(Map<String, Object> arguments, String... keys) {
        for (String key : keys) {
            String value = stringArg(arguments, key);
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JsonProcessingException exception) {
            return "{}";
        }
    }
}
