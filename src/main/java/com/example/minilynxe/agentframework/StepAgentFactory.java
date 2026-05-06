package com.example.minilynxe.agentframework;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.example.minilynxe.recorder.AgentRun;
import com.example.minilynxe.recorder.ExecutionRecorder;
import com.example.minilynxe.recorder.ModelTurnRecord;
import com.example.minilynxe.recorder.StepRunRecord;
import com.example.minilynxe.runtime.InvocationSnapshot;
import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.template.FuncAgentStep;
import com.example.minilynxe.tool.TerminateTools;
import com.example.minilynxe.tooling.FuncAgentToolCallback;
import com.example.minilynxe.tooling.MiniToolCallbackRegistry;
import com.example.minilynxe.tooling.RecordingToolCallback;
import com.example.minilynxe.tooling.ToolContextFactory;
import com.example.minilynxe.tooling.ToolIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Component
public class StepAgentFactory {

    private final ChatModel chatModel;
    private final ToolCallingManager toolCallingManager;
    private final MiniToolCallbackRegistry toolCallbackRegistry;
    private final ToolContextFactory toolContextFactory;
    private final ExecutionRecorder executionRecorder;
    private final ObjectMapper objectMapper;
    private final AgentInstructionBuilder instructionBuilder;
    private final MiniLynxeAgentFactory miniLynxeAgentFactory;
    private final AgentRuntimeProperties runtimeProperties;

    public StepAgentFactory(
            ChatModel chatModel,
            ToolCallingManager toolCallingManager,
            MiniToolCallbackRegistry toolCallbackRegistry,
            ToolContextFactory toolContextFactory,
            ExecutionRecorder executionRecorder,
            ObjectMapper objectMapper,
            AgentInstructionBuilder instructionBuilder,
            MiniLynxeAgentFactory miniLynxeAgentFactory,
            AgentRuntimeProperties runtimeProperties
    ) {
        this.chatModel = chatModel;
        this.toolCallingManager = toolCallingManager;
        this.toolCallbackRegistry = toolCallbackRegistry;
        this.toolContextFactory = toolContextFactory;
        this.executionRecorder = executionRecorder;
        this.objectMapper = objectMapper;
        this.instructionBuilder = instructionBuilder;
        this.miniLynxeAgentFactory = miniLynxeAgentFactory;
        this.runtimeProperties = runtimeProperties;
    }

    public StepAgent createStepAgent(FuncAgentStep step, InvocationSnapshot snapshot) {
        if (step == null) {
            throw new IllegalArgumentException("step is required");
        }
        List<String> allowedToolKeys = step.getAllowedToolKeys() == null ? List.of() : List.copyOf(step.getAllowedToolKeys());
        ToolCallback[] callbacks = toolCallbackRegistry.resolveCallbacks(allowedToolKeys);
        String instruction = instructionBuilder.build(step);
        if (allowedToolKeys.contains(TerminateTools.TOOL_KEY)) {
            instruction = instruction + "\nIf this step asks for termination or a final answer, a native terminateTool call is mandatory. "
                    + "Do not answer directly instead of calling terminateTool.";
        }
        if (allowedToolKeys.contains(FuncAgentToolCallback.TOOL_KEY)) {
            instruction = instruction + "\nIf this step asks to call another Func-Agent, a native callFuncAgentTool call is mandatory. "
                    + "Do not answer directly instead of calling callFuncAgentTool.";
        }
        String model = StringUtils.hasText(step.getModelName()) ? step.getModelName().trim() : runtimeProperties.defaultModel();
        ReactAgent frameworkAgent = miniLynxeAgentFactory.createReactAgent(
                step.getAgentName(),
                instruction,
                model,
                callbacks,
                Map.of(),
                runtimeProperties.maxRounds()
        );
        return new StepAgent(
                step.getAgentName(),
                model,
                instruction,
                allowedToolKeys,
                callbacks,
                frameworkAgent,
                runtimeProperties.maxRounds()
        );
    }

    public AgentInvocationResult invokeStepAgent(
            StepAgent agent,
            AgentRun run,
            StepRunRecord stepRun,
            String graphNodeId,
            InvocationSnapshot snapshot,
            String userInput
    ) {
        return invokeStepAgent(agent, run, stepRun, graphNodeId, snapshot, userInput, null);
    }

    public AgentInvocationResult invokeStepAgent(
            StepAgent agent,
            AgentRun run,
            StepRunRecord stepRun,
            String graphNodeId,
            InvocationSnapshot snapshot,
            String userInput,
            Map<String, Object> graphSignal
    ) {
        MiniExecutionContext context = executionContext(run, snapshot);
        List<ToolCallback> callbacks = recordingCallbacks(agent.allowedToolKeys(), agent.toolCallbacks());
        List<Message> messages = List.of(
                new SystemMessage(agent.instruction()),
                new UserMessage(userInput)
        );

        ChatResponse response = null;
        int roundIndex = 1;
        int modelCallCount = 0;
        int toolCallCount = 0;
        boolean terminableToolCalled = false;

        while (roundIndex <= agent.maxRounds()) {
            ModelTurnRecord modelTurn = executionRecorder.startModelTurn(
                    run,
                    stepRun,
                    graphNodeId,
                    roundIndex,
                    agent.modelName(),
                    writeJson(formatMessages(messages))
            );
            Prompt prompt = prompt(
                    messages,
                    agent.modelName(),
                    callbacks,
                    context,
                    stepRun,
                    primaryTool(agent.allowedToolKeys()),
                    graphSignal
            );
            response = chatModel.call(prompt);
            modelCallCount++;
            executionRecorder.incrementModelCallCount(run);

            boolean hasToolCalls = response.hasToolCalls();
            executionRecorder.finishModelTurn(
                    modelTurn,
                    writeJson(responseSummary(response)),
                    hasToolCalls,
                    finishReason(response),
                    writeJson(tokenUsage(response))
            );

            if (!hasToolCalls) {
                break;
            }

            int currentToolCallCount = countToolCalls(response);
            toolCallCount += currentToolCallCount;
            for (int i = 0; i < currentToolCallCount; i++) {
                executionRecorder.incrementToolCallCount(run);
            }
            terminableToolCalled = terminableToolCalled || hasTerminableToolCall(response);

            ToolExecutionResult toolExecutionResult = toolCallingManager.executeToolCalls(prompt, response);
            if (terminableToolCalled) {
                String finalAnswer = signalText(graphSignal, "finalResult");
                if (!StringUtils.hasText(finalAnswer)) {
                    throw new IllegalStateException("terminateTool did not provide finalAnswer");
                }
                return new AgentInvocationResult(
                        finalAnswer,
                        modelCallCount,
                        toolCallCount,
                        true,
                        finalAnswer
                );
            }
            messages = toolExecutionResult.conversationHistory();
            roundIndex++;
        }

        if (response != null && response.hasToolCalls()) {
            throw new IllegalStateException("Exceeded max tool calling rounds: " + agent.maxRounds());
        }

        return new AgentInvocationResult(responseText(response), modelCallCount, toolCallCount, terminableToolCalled, null);
    }

    private Prompt prompt(
            List<Message> messages,
            String model,
            List<ToolCallback> callbacks,
            MiniExecutionContext context,
            StepRunRecord stepRun,
            ToolIdentity primaryTool,
            Map<String, Object> graphSignal
    ) {
        ToolContext toolContext = toolContextFactory.create(context, stepRun, null, primaryTool, graphSignal);
        ToolCallingChatOptions chatOptions = ToolCallingChatOptions.builder()
                .model(model)
                .toolCallbacks(callbacks)
                .internalToolExecutionEnabled(false)
                .toolContext(toolContext.getContext())
                .build();
        return new Prompt(messages, chatOptions);
    }

    private String signalText(Map<String, Object> graphSignal, String key) {
        if (graphSignal == null) {
            return null;
        }
        Object value = graphSignal.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private MiniExecutionContext executionContext(AgentRun run, InvocationSnapshot snapshot) {
        MiniExecutionContext context = snapshot == null ? new MiniExecutionContext() : snapshot.toExecutionContext();
        context.setRunId(run.getId());
        context.setRootRunId(run.getRootRunId());
        context.setParentRunId(run.getParentRunId());
        context.setCurrentRunId(run.getCurrentRunId());
        context.setRunDepth(run.getRunDepth());
        return context;
    }

    private List<ToolCallback> recordingCallbacks(List<String> allowedToolKeys, ToolCallback[] callbacks) {
        if (callbacks == null || callbacks.length == 0) {
            return List.of();
        }
        List<ToolCallback> recordingCallbacks = new ArrayList<>();
        for (int i = 0; i < callbacks.length; i++) {
            ToolIdentity identity = toolCallbackRegistry.identityByToolKey(allowedToolKeys.get(i));
            recordingCallbacks.add(new RecordingToolCallback(identity, callbacks[i], executionRecorder, objectMapper));
        }
        return recordingCallbacks;
    }

    private ToolIdentity primaryTool(List<String> allowedToolKeys) {
        if (allowedToolKeys == null || allowedToolKeys.isEmpty()) {
            return null;
        }
        return toolCallbackRegistry.identityByToolKey(allowedToolKeys.get(0));
    }

    private boolean hasTerminableToolCall(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return false;
        }
        return response.getResult().getOutput().getToolCalls().stream()
                .map(toolCall -> toolCallbackRegistry.identityByModelToolName(toolCall.name()))
                .anyMatch(ToolIdentity::terminable);
    }

    private int countToolCalls(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return 0;
        }
        return response.getResult().getOutput().getToolCalls().size();
    }

    private String responseText(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return "";
        }
        String text = response.getResult().getOutput().getText();
        return text == null ? "" : text;
    }

    private String finishReason(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getMetadata() == null) {
            return null;
        }
        return response.getResult().getMetadata().getFinishReason();
    }

    private Object tokenUsage(ChatResponse response) {
        if (response == null || response.getMetadata() == null) {
            return Map.of();
        }
        Object usage = response.getMetadata().getUsage();
        return usage == null ? Map.of() : usage;
    }

    private Map<String, Object> responseSummary(ChatResponse response) {
        return Map.of(
                "text", responseText(response),
                "hasToolCalls", response != null && response.hasToolCalls(),
                "toolCalls", toolCallNames(response)
        );
    }

    private List<String> toolCallNames(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return List.of();
        }
        return response.getResult().getOutput().getToolCalls().stream()
                .map(toolCall -> toolCall.name() + "(" + toolCall.id() + ")")
                .toList();
    }

    private List<Map<String, String>> formatMessages(List<Message> messages) {
        return messages.stream()
                .map(message -> Map.of(
                        "type", message.getMessageType().name(),
                        "text", message.getText() == null ? "" : message.getText()
                ))
                .toList();
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            return "{}";
        }
    }

    public record StepAgent(
            String name,
            String modelName,
            String instruction,
            List<String> allowedToolKeys,
            ToolCallback[] toolCallbacks,
            ReactAgent frameworkAgent,
            int maxRounds
    ) {
        public StepAgent {
            allowedToolKeys = allowedToolKeys == null ? List.of() : List.copyOf(allowedToolKeys);
            toolCallbacks = toolCallbacks == null ? new ToolCallback[0] : Arrays.copyOf(toolCallbacks, toolCallbacks.length);
        }
    }
}
