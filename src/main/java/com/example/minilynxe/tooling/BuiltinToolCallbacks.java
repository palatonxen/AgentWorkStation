package com.example.minilynxe.tooling;

import com.example.minilynxe.tool.CalculatorTools;
import com.example.minilynxe.tool.JsonTools;
import com.example.minilynxe.tool.MarkdownTools;
import com.example.minilynxe.tool.MockMcpTools;
import com.example.minilynxe.tool.ObservationTools;
import com.example.minilynxe.tool.TerminateTools;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class BuiltinToolCallbacks {

    private final ToolKeyMapper toolKeyMapper;
    private final ObservationTools observationTools;
    private final MarkdownTools markdownTools;
    private final JsonTools jsonTools;
    private final CalculatorTools calculatorTools;
    private final TerminateTools terminateTools;
    private final MockMcpTools mockMcpTools;
    private final FuncAgentToolCallback funcAgentToolCallback;

    public BuiltinToolCallbacks(
            ToolKeyMapper toolKeyMapper,
            ObservationTools observationTools,
            MarkdownTools markdownTools,
            JsonTools jsonTools,
            CalculatorTools calculatorTools,
            TerminateTools terminateTools,
            MockMcpTools mockMcpTools,
            FuncAgentToolCallback funcAgentToolCallback
    ) {
        this.toolKeyMapper = toolKeyMapper;
        this.observationTools = observationTools;
        this.markdownTools = markdownTools;
        this.jsonTools = jsonTools;
        this.calculatorTools = calculatorTools;
        this.terminateTools = terminateTools;
        this.mockMcpTools = mockMcpTools;
        this.funcAgentToolCallback = funcAgentToolCallback;
    }

    public List<RegisteredCallback> callbacks() {
        return List.of(
                callback(identity(
                                ObservationTools.TOOL_KEY,
                                "builtin",
                                "observationTool",
                                "Record a visible observation for the current agent step.",
                                false
                        ),
                        FunctionToolCallback
                                .builder(toolKeyMapper.toModelToolName(ObservationTools.TOOL_KEY),
                                        (ObservationArgs args, org.springframework.ai.chat.model.ToolContext context) ->
                                                observationTools.observationTool(args.observation(), context))
                                .description("Record a visible observation for the current agent step.")
                                .inputType(ObservationArgs.class)
                                .build()),
                callback(identity(
                                MarkdownTools.TOOL_KEY,
                                "builtin",
                                "markdownTool",
                                "Format a title and body as a small Markdown document.",
                                false
                        ),
                        FunctionToolCallback
                                .builder(toolKeyMapper.toModelToolName(MarkdownTools.TOOL_KEY),
                                        (MarkdownArgs args, org.springframework.ai.chat.model.ToolContext context) ->
                                                markdownTools.markdownTool(args.title(), args.content(), context))
                                .description("Format a title and body as a small Markdown document.")
                                .inputType(MarkdownArgs.class)
                                .build()),
                callback(identity(
                                JsonTools.TOOL_KEY,
                                "builtin",
                                "extractJsonTool",
                                "Extract the first valid JSON object or array from text.",
                                false
                        ),
                        FunctionToolCallback
                                .builder(toolKeyMapper.toModelToolName(JsonTools.TOOL_KEY),
                                        (TextArgs args, org.springframework.ai.chat.model.ToolContext context) ->
                                                jsonTools.extractJsonTool(args.text(), context))
                                .description("Extract the first valid JSON object or array from text.")
                                .inputType(TextArgs.class)
                                .build()),
                callback(identity(
                                CalculatorTools.TOOL_KEY,
                                "builtin",
                                "calculatorTool",
                                "Calculate a safe arithmetic expression with +, -, *, / and parentheses.",
                                false
                        ),
                        FunctionToolCallback
                                .builder(toolKeyMapper.toModelToolName(CalculatorTools.TOOL_KEY),
                                        (ExpressionArgs args, org.springframework.ai.chat.model.ToolContext context) ->
                                                calculatorTools.calculatorTool(args.expression(), context))
                                .description("Calculate a safe arithmetic expression with +, -, *, / and parentheses.")
                                .inputType(ExpressionArgs.class)
                                .build()),
                callback(identity(
                                TerminateTools.TOOL_KEY,
                                "builtin",
                                "terminateTool",
                                "Return the final answer.",
                                true
                        ),
                        FunctionToolCallback
                                .builder(toolKeyMapper.toModelToolName(TerminateTools.TOOL_KEY),
                                        (TerminateArgs args, org.springframework.ai.chat.model.ToolContext context) ->
                                                terminateTools.terminateTool(args.finalAnswer(), context))
                                .description("Return the final answer.")
                                .inputType(TerminateArgs.class)
                                .build()),
                callback(identity(
                                MockMcpTools.TOOL_KEY,
                                "mockMcp",
                                "searchTool",
                                "Return a deterministic mock search result for learning and tests.",
                                false
                        ),
                        FunctionToolCallback
                                .builder(toolKeyMapper.toModelToolName(MockMcpTools.TOOL_KEY),
                                        (QueryArgs args, org.springframework.ai.chat.model.ToolContext context) ->
                                                mockMcpTools.searchTool(args.query(), context))
                                .description("Return a deterministic mock search result for learning and tests.")
                                .inputType(QueryArgs.class)
                                .build()),
                callback(identity(
                                FuncAgentToolCallback.TOOL_KEY,
                                "builtin",
                                "callFuncAgentTool",
                                "Call a published Func-Agent by serviceGroup and toolName.",
                                false
                        ),
                        funcAgentToolCallback)
        );
    }

    private RegisteredCallback callback(ToolIdentity identity, ToolCallback callback) {
        return new RegisteredCallback(identity, callback);
    }

    private ToolIdentity identity(
            String toolKey,
            String serviceGroup,
            String toolName,
            String description,
            boolean terminable
    ) {
        return new ToolIdentity(
                toolKey,
                toolKeyMapper.toModelToolName(toolKey),
                serviceGroup,
                toolName,
                description,
                terminable,
                true
        );
    }

    public record RegisteredCallback(ToolIdentity identity, ToolCallback callback) {
    }

    public record ObservationArgs(String observation) {
    }

    public record MarkdownArgs(String title, String content) {
    }

    public record TextArgs(String text) {
    }

    public record ExpressionArgs(String expression) {
    }

    public record TerminateArgs(String finalAnswer) {
    }

    public record QueryArgs(String query) {
    }
}
