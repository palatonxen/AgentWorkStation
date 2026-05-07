package com.example.agentworkstation.agentframework;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.example.agentworkstation.recorder.AgentRun;
import com.example.agentworkstation.recorder.ExecutionRecorder;
import com.example.agentworkstation.recorder.ModelTurnRecord;
import com.example.agentworkstation.recorder.StepRunRecord;
import com.example.agentworkstation.runtime.ExecutionBudget;
import com.example.agentworkstation.runtime.InvocationSnapshot;
import com.example.agentworkstation.runtime.AgentExecutionContext;
import com.example.agentworkstation.template.FuncAgentStep;
import com.example.agentworkstation.tool.TerminateTools;
import com.example.agentworkstation.tooling.FuncAgentToolCallback;
import com.example.agentworkstation.tooling.AgentToolCallbackRegistry;
import com.example.agentworkstation.tooling.RecordingToolCallback;
import com.example.agentworkstation.tooling.ToolContextFactory;
import com.example.agentworkstation.tooling.ToolExecutionPolicy;
import com.example.agentworkstation.tooling.ToolIdentity;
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
    private final AgentToolCallbackRegistry toolCallbackRegistry;
    private final ToolContextFactory toolContextFactory;
    private final ExecutionRecorder executionRecorder;
    private final ObjectMapper objectMapper;
    private final AgentInstructionBuilder instructionBuilder;
    private final AgentWorkStationAgentFactory agentWorkStationAgentFactory;
    private final AgentRuntimeProperties runtimeProperties;
    private final ModelCallPolicy modelCallPolicy;
    private final ToolExecutionPolicy toolExecutionPolicy;
    private final ExecutionBudget executionBudget;

    public StepAgentFactory(
            ChatModel chatModel,
            ToolCallingManager toolCallingManager,
            AgentToolCallbackRegistry toolCallbackRegistry,
            ToolContextFactory toolContextFactory,
            ExecutionRecorder executionRecorder,
            ObjectMapper objectMapper,
            AgentInstructionBuilder instructionBuilder,
            AgentWorkStationAgentFactory agentWorkStationAgentFactory,
            AgentRuntimeProperties runtimeProperties,
            ModelCallPolicy modelCallPolicy,
            ToolExecutionPolicy toolExecutionPolicy,
            ExecutionBudget executionBudget
    ) {
        this.chatModel = chatModel;
        this.toolCallingManager = toolCallingManager;
        this.toolCallbackRegistry = toolCallbackRegistry;
        this.toolContextFactory = toolContextFactory;
        this.executionRecorder = executionRecorder;
        this.objectMapper = objectMapper;
        this.instructionBuilder = instructionBuilder;
        this.agentWorkStationAgentFactory = agentWorkStationAgentFactory;
        this.runtimeProperties = runtimeProperties;
        this.modelCallPolicy = modelCallPolicy;
        this.toolExecutionPolicy = toolExecutionPolicy;
        this.executionBudget = executionBudget;
    }

    public StepAgent createStepAgent(FuncAgentStep step, InvocationSnapshot snapshot) {
        if (step == null) {
            throw new IllegalArgumentException("step is required");
        }
        // Step 的工具白名单先经过策略校验，再解析成模型可见的 ToolCallback。
        // 模型只能看到当前 Step 允许的工具，不能越权调用其他工具。
        List<String> allowedToolKeys = step.getAllowedToolKeys() == null ? List.of() : List.copyOf(step.getAllowedToolKeys());
        toolExecutionPolicy.assertAllowedToolKeys(allowedToolKeys);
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
        String model = modelCallPolicy.resolveModel(step.getModelName());
        ReactAgent frameworkAgent = agentWorkStationAgentFactory.createReactAgent(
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
        AgentExecutionContext context = executionContext(run, snapshot);
        List<ToolCallback> callbacks = recordingCallbacks(agent.allowedToolKeys(), agent.toolCallbacks());
        // Prompt 安全边界：模板指令进入 SystemMessage，用户输入进入 UserMessage。
        // 不把用户输入拼进系统规则，避免用户内容改写运行边界。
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
            // 每一轮模型调用都会记录输入消息、模型名、输出摘要和 token 使用情况。
            ModelTurnRecord modelTurn = executionRecorder.startModelTurn(
                    run,
                    stepRun,
                    graphNodeId,
                    roundIndex,
                    agent.modelName(),
                    writeJson(formatMessages(messages))
            );
            Prompt prompt;
            boolean hasToolCalls;
            try {
                prompt = prompt(
                        messages,
                        agent.modelName(),
                        callbacks,
                        context,
                        stepRun,
                        primaryTool(agent.allowedToolKeys()),
                        graphSignal
                );
                executionBudget.assertModelCallAllowed(run);
                response = chatModel.call(prompt);
                modelCallCount++;
                run = executionRecorder.incrementModelCallCount(run);

                hasToolCalls = response.hasToolCalls();
                executionRecorder.finishModelTurn(
                        modelTurn,
                        writeJson(responseSummary(response)),
                        hasToolCalls,
                        finishReason(response),
                        writeJson(tokenUsage(response))
                );
            } catch (RuntimeException exception) {
                executionRecorder.failModelTurn(modelTurn, messageOf(exception));
                throw exception;
            }

            if (!hasToolCalls) {
                break;
            }

            // 先校验模型请求的工具是否在当前 Step 白名单中，再让 ToolCallingManager 执行。
            validateToolCalls(response, agent.allowedToolKeys(), run, stepRun);
            int currentToolCallCount = countToolCalls(response);
            executionBudget.assertToolCallsAllowed(run, currentToolCallCount);
            toolCallCount += currentToolCallCount;
            for (int i = 0; i < currentToolCallCount; i++) {
                run = executionRecorder.incrementToolCallCount(run);
            }
            terminableToolCalled = terminableToolCalled || hasTerminableToolCall(response);

            ToolExecutionResult toolExecutionResult = toolCallingManager.executeToolCalls(prompt, response);
            if (terminableToolCalled) {
                // terminateTool 通过 ToolContext 写回 graphSignal，Step 收到后立即结束 Graph。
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
            AgentExecutionContext context,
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

    private AgentExecutionContext executionContext(AgentRun run, InvocationSnapshot snapshot) {
        AgentExecutionContext context = snapshot == null ? new AgentExecutionContext() : snapshot.toExecutionContext();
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
            // RecordingToolCallback 不改变工具业务逻辑，只负责把真实调用落到 ToolCallRecord。
            recordingCallbacks.add(new RecordingToolCallback(identity, callbacks[i], executionRecorder, objectMapper));
        }
        return recordingCallbacks;
    }

    private void validateToolCalls(ChatResponse response,
                                   List<String> allowedToolKeys,
                                   AgentRun run,
                                   StepRunRecord stepRun) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return;
        }
        response.getResult().getOutput().getToolCalls().forEach(toolCall -> {
            try {
                toolExecutionPolicy.assertAllowedByModelToolName(toolCall.name(), allowedToolKeys);
            } catch (RuntimeException exception) {
                recordRejectedToolCall(run, stepRun, toolCall.name(), toolCall.id(), messageOf(exception));
                throw exception;
            }
        });
    }

    private void recordRejectedToolCall(AgentRun run,
                                        StepRunRecord stepRun,
                                        String modelToolName,
                                        String modelToolCallId,
                                        String errorMessage) {
        ToolIdentity identity = toolCallbackRegistry.identityByModelToolNameOrNull(modelToolName);
        String toolKey = identity == null ? "unknown." + modelToolName : identity.toolKey();
        String serviceGroup = identity == null ? "unknown" : identity.serviceGroup();
        String toolName = identity == null ? modelToolName : identity.toolName();
        executionRecorder.failToolCall(
                run,
                stepRun,
                null,
                toolKey,
                serviceGroup,
                toolName,
                writeJson(Map.of(
                        "modelToolName", modelToolName == null ? "" : modelToolName,
                        "modelToolCallId", modelToolCallId == null ? "" : modelToolCallId
                )),
                errorMessage,
                identity != null && identity.terminable()
        );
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

    private String messageOf(RuntimeException exception) {
        return exception.getMessage() == null ? exception.getClass().getName() : exception.getMessage();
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
