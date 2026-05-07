package com.example.agentworkstation.llm;

import com.example.agentworkstation.recorder.AgentRun;
import com.example.agentworkstation.recorder.AgentRunRepository;
import com.example.agentworkstation.recorder.ExecutionRecorder;
import com.example.agentworkstation.recorder.RunRecordContext;
import com.example.agentworkstation.recorder.StepRunRecord;
import com.example.agentworkstation.recorder.ThinkActRecord;
import com.example.agentworkstation.runtime.InvocationSnapshot;
import com.example.agentworkstation.runtime.AgentExecutionContext;
import com.example.agentworkstation.runtime.RequestSource;
import com.example.agentworkstation.template.FuncAgentStep;
import com.example.agentworkstation.tool.CalculatorTools;
import com.example.agentworkstation.tooling.AgentToolCallbackRegistry;
import com.example.agentworkstation.tooling.RecordingToolCallback;
import com.example.agentworkstation.tooling.ToolContextFactory;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class RealToolCallingService {

    private static final String DEV_TEMPLATE_ID = "dev-real-tool-calling";
    private static final String DEV_TEMPLATE_NAME = "Real Tool Calling Dev Runtime";
    private static final String DEFAULT_CALCULATOR_MODEL = "qwen-plus";
    private static final int DEFAULT_MAX_TOOL_ROUNDS = 4;

    private final ChatModel chatModel;
    private final ToolCallingManager toolCallingManager;
    private final AgentToolCallbackRegistry toolCallbackRegistry;
    private final ToolContextFactory toolContextFactory;
    private final ExecutionRecorder executionRecorder;
    private final AgentRunRepository agentRunRepository;
    private final ObjectMapper objectMapper;
    private final String defaultModel;

    public RealToolCallingService(
            ChatModel chatModel,
            ToolCallingManager toolCallingManager,
            AgentToolCallbackRegistry toolCallbackRegistry,
            ToolContextFactory toolContextFactory,
            ExecutionRecorder executionRecorder,
            AgentRunRepository agentRunRepository,
            ObjectMapper objectMapper,
            @Value("${agent-workstation.llm.default-model:" + DEFAULT_CALCULATOR_MODEL + "}") String defaultModel
    ) {
        this.chatModel = chatModel;
        this.toolCallingManager = toolCallingManager;
        this.toolCallbackRegistry = toolCallbackRegistry;
        this.toolContextFactory = toolContextFactory;
        this.executionRecorder = executionRecorder;
        this.agentRunRepository = agentRunRepository;
        this.objectMapper = objectMapper;
        this.defaultModel = defaultModel;
    }

    public RealToolCallingResult calculate(RealToolCallingRequest request) {
        String expression = requiredExpression(request);
        String model = StringUtils.hasText(request == null ? null : request.model())
                ? request.model().trim()
                : defaultModel;
        List<String> allowedToolKeys = allowedToolKeys(request);
        int maxToolRounds = maxToolRounds(request);

        AgentRun run = createRun(expression);
        executionRecorder.markRunRunning(run);
        StepRunRecord stepRun = executionRecorder.startStep(run, calculatorStep(model), runRecordContext(expression));

        AgentExecutionContext context = executionContext(run, expression);
        ToolIdentity primaryTool = toolCallbackRegistry.identityByToolKey(allowedToolKeys.get(0));
        List<ToolCallback> toolCallbacks = recordingCallbacks(allowedToolKeys);
        List<Message> messages = List.of(
                new SystemMessage(systemPrompt()),
                new UserMessage(userPrompt(expression))
        );

        int modelCallCount = 0;
        int toolCallCount = 0;
        ThinkActRecord thinkAct = null;

        try {
            thinkAct = executionRecorder.startThinkAct(
                    runRecordContext(expression),
                    stepRun,
                    1,
                    formatMessages(messages)
            );
            Prompt prompt = prompt(messages, model, toolCallbacks, context, stepRun, thinkAct, primaryTool);
            ChatResponse response = chatModel.call(prompt);
            modelCallCount++;

            while (response.hasToolCalls()) {
                if (modelCallCount > maxToolRounds) {
                    throw new IllegalStateException("Exceeded max tool calling rounds: " + maxToolRounds);
                }
                toolCallCount += countToolCalls(response);
                finishToolTurn(thinkAct, response);

                ToolExecutionResult toolExecutionResult = toolCallingManager.executeToolCalls(prompt, response);
                executionRecorder.updateThinkActObservation(
                        thinkAct,
                        "Tool calling manager returned " + toolExecutionResult.conversationHistory().size()
                                + " conversation messages."
                );
                executionRecorder.finishThinkAct(thinkAct);

                List<Message> conversationHistory = toolExecutionResult.conversationHistory();
                thinkAct = executionRecorder.startThinkAct(
                        runRecordContext(expression),
                        stepRun,
                        modelCallCount + 1,
                        formatMessages(conversationHistory)
                );
                prompt = prompt(conversationHistory, model, toolCallbacks, context, stepRun, thinkAct, primaryTool);
                response = chatModel.call(prompt);
                modelCallCount++;
            }

            String finalText = responseText(response);
            executionRecorder.finishThinkActModelOutput(thinkAct, finalText);
            executionRecorder.updateThinkActAction(thinkAct, "FINAL_ANSWER", finalText);
            executionRecorder.finishThinkAct(thinkAct);
            executionRecorder.finishStep(stepRun, finalText);
            executionRecorder.finishRun(run, finalText);

            return new RealToolCallingResult(
                    run.getId(),
                    stepRun.getId(),
                    finalText,
                    model,
                    modelCallCount,
                    toolCallCount
            );
        } catch (RuntimeException exception) {
            executionRecorder.failStep(stepRun, messageOf(exception));
            executionRecorder.failRun(run, messageOf(exception));
            throw exception;
        }
    }

    private Prompt prompt(
            List<Message> messages,
            String model,
            List<ToolCallback> toolCallbacks,
            AgentExecutionContext context,
            StepRunRecord stepRun,
            ThinkActRecord thinkAct,
            ToolIdentity primaryTool
    ) {
        ToolContext toolContext = toolContextFactory.create(context, stepRun, thinkAct, primaryTool);
        ToolCallingChatOptions chatOptions = ToolCallingChatOptions.builder()
                .model(model)
                .toolCallbacks(toolCallbacks)
                .internalToolExecutionEnabled(false)
                .toolContext(toolContext.getContext())
                .build();
        return new Prompt(messages, chatOptions);
    }

    private List<ToolCallback> recordingCallbacks(List<String> allowedToolKeys) {
        ToolCallback[] callbacks = toolCallbackRegistry.resolveCallbacks(allowedToolKeys);
        List<ToolCallback> recordingCallbacks = new ArrayList<>();
        for (int i = 0; i < callbacks.length; i++) {
            ToolIdentity identity = toolCallbackRegistry.identityByToolKey(allowedToolKeys.get(i));
            recordingCallbacks.add(new RecordingToolCallback(
                    identity,
                    callbacks[i],
                    executionRecorder,
                    objectMapper
            ));
        }
        return recordingCallbacks;
    }

    private AgentRun createRun(String expression) {
        AgentRun run = new AgentRun();
        String runId = UUID.randomUUID().toString();
        run.setId(runId);
        run.setTemplateId(DEV_TEMPLATE_ID);
        run.setTemplateName(DEV_TEMPLATE_NAME);
        run.setUserInput(expression);
        run.setInputParamsJson(writeJson(Map.of("expression", expression)));
        run.setRequestSource(RequestSource.HTTP_REQUEST);
        run.setInvocationSnapshotJson(writeJson(new InvocationSnapshot(
                runId,
                runId,
                null,
                runId,
                0,
                RequestSource.HTTP_REQUEST,
                null,
                null,
                expression,
                Map.of("expression", expression),
                DEV_TEMPLATE_ID,
                DEV_TEMPLATE_NAME,
                null,
                null,
                null,
                null
        )));
        return agentRunRepository.save(run);
    }

    private FuncAgentStep calculatorStep(String model) {
        FuncAgentStep step = new FuncAgentStep();
        step.setStepOrder(1);
        step.setAgentName("real-tool-calling-calculator");
        step.setInstruction(systemPrompt());
        step.setModelName(model);
        step.setAllowedToolKeys(List.of(CalculatorTools.TOOL_KEY));
        return step;
    }

    private RunRecordContext runRecordContext(String expression) {
        return new RunRecordContext(
                null,
                null,
                null,
                0,
                expression,
                writeJson(Map.of("expression", expression)),
                expression
        );
    }

    private AgentExecutionContext executionContext(AgentRun run, String expression) {
        AgentExecutionContext context = new AgentExecutionContext();
        context.setRunId(run.getId());
        context.setRootRunId(run.getRootRunId());
        context.setCurrentRunId(run.getCurrentRunId());
        context.setParentRunId(run.getParentRunId());
        context.setRunDepth(run.getRunDepth());
        context.setRequestSource(RequestSource.HTTP_REQUEST);
        context.setUserInput(expression);
        context.setInputParams(Map.of("expression", expression));
        return context;
    }

    private void finishToolTurn(ThinkActRecord thinkAct, ChatResponse response) {
        String modelOutput = responseText(response);
        executionRecorder.finishThinkActModelOutput(thinkAct, modelOutput);
        executionRecorder.updateThinkActAction(
                thinkAct,
                "TOOL_CALL",
                toolCallNames(response)
        );
    }

    private String systemPrompt() {
        return """
                You are a calculation agent. For any arithmetic expression, you must call calculatorTool.
                Do not solve arithmetic mentally. After calculatorTool returns, answer with the final numeric result.
                """;
    }

    private String userPrompt(String expression) {
        return "Use calculatorTool to calculate this exact expression before answering: " + expression;
    }

    private String requiredExpression(RealToolCallingRequest request) {
        String expression = request == null ? null : request.expression();
        if (!StringUtils.hasText(expression)) {
            throw new IllegalArgumentException("expression is required");
        }
        return expression.trim();
    }

    private List<String> allowedToolKeys(RealToolCallingRequest request) {
        if (request == null || request.allowedToolKeys() == null || request.allowedToolKeys().isEmpty()) {
            return List.of(CalculatorTools.TOOL_KEY);
        }
        return List.copyOf(request.allowedToolKeys());
    }

    private int maxToolRounds(RealToolCallingRequest request) {
        if (request == null || request.maxToolRounds() == null || request.maxToolRounds() < 1) {
            return DEFAULT_MAX_TOOL_ROUNDS;
        }
        return request.maxToolRounds();
    }

    private int countToolCalls(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return 0;
        }
        return response.getResult().getOutput().getToolCalls().size();
    }

    private String toolCallNames(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return "";
        }
        return response.getResult().getOutput().getToolCalls().stream()
                .map(toolCall -> toolCall.name() + "(" + toolCall.id() + ")")
                .toList()
                .toString();
    }

    private String responseText(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return "";
        }
        String text = response.getResult().getOutput().getText();
        return text == null ? "" : text;
    }

    private String formatMessages(List<Message> messages) {
        return messages.stream()
                .map(message -> message.getMessageType() + ": " + nullToEmpty(message.getText()))
                .toList()
                .toString();
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            return "{}";
        }
    }

    private String messageOf(Exception exception) {
        return StringUtils.hasText(exception.getMessage()) ? exception.getMessage() : exception.getClass().getName();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
