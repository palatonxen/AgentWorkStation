package com.example.minilynxe.agent;

import com.example.minilynxe.recorder.ExecutionRecorder;
import com.example.minilynxe.recorder.RunRecordContext;
import com.example.minilynxe.recorder.StepRunRecord;
import com.example.minilynxe.recorder.ThinkActRecord;
import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.template.FuncAgentStep;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Legacy hand-written ReAct loop.
 * Retained only until FuncAgentTemplate is compiled to Spring AI Alibaba Graph.
 */
@Component
@Deprecated(since = "0.2.0", forRemoval = true)
public class MiniAgentLoop {

    private final LlmClientPort llmClient;
    private final MiniAgentMessageBuilder messageBuilder;
    private final ToolCallDispatcher toolCallDispatcher;
    private final ExecutionRecorder executionRecorder;

    public MiniAgentLoop(
            LlmClientPort llmClient,
            MiniAgentMessageBuilder messageBuilder,
            ToolCallDispatcher toolCallDispatcher,
            ExecutionRecorder executionRecorder
    ) {
        this.llmClient = llmClient;
        this.messageBuilder = messageBuilder;
        this.toolCallDispatcher = toolCallDispatcher;
        this.executionRecorder = executionRecorder;
    }

    public MiniAgentResult run(
            MiniExecutionContext context,
            FuncAgentStep step,
            StepRunRecord stepRun,
            int maxStepsPerAgent
    ) {
        int maxRounds = maxStepsPerAgent < 1 ? 1 : maxStepsPerAgent;
        MiniAgentState state = MiniAgentState.READY;
        List<MiniAgentMessage> messages = new ArrayList<>(messageBuilder.initialMessages(context, step));

        for (int round = 1; round <= maxRounds; round++) {
            state = MiniAgentState.RUNNING;
            String modelInput = messageBuilder.modelInput(messages);
            ThinkActRecord thinkAct = executionRecorder.startThinkAct(
                    toRecordContext(context),
                    stepRun,
                    round,
                    modelInput
            );

            try {
                LlmClientResponse response = llmClient.call(messages);
                String modelOutput = visibleModelOutput(response);
                executionRecorder.finishThinkActModelOutput(thinkAct, modelOutput);

                if (!response.hasToolCalls()) {
                    state = MiniAgentState.COMPLETED;
                    executionRecorder.finishThinkAct(thinkAct);
                    return MiniAgentResult.completed(modelOutput);
                }

                state = MiniAgentState.TOOL_CALLING;
                StringBuilder observations = new StringBuilder();
                for (ToolCallRequest toolCall : response.toolCalls()) {
                    String actionSummary = StringUtils.hasText(toolCall.actionSummary())
                            ? toolCall.actionSummary()
                            : "Call tool " + toolCall.toolKey();
                    executionRecorder.updateThinkActAction(thinkAct, "TOOL_CALL", actionSummary);
                    ToolDispatchResult dispatchResult = toolCallDispatcher.dispatch(context, step, stepRun, thinkAct, toolCall);
                    if (!dispatchResult.success()) {
                        state = MiniAgentState.FAILED;
                        executionRecorder.updateThinkActObservation(thinkAct, dispatchResult.errorMessage());
                        executionRecorder.finishThinkAct(thinkAct);
                        return MiniAgentResult.failed(dispatchResult.errorMessage());
                    }

                    observations.append(dispatchResult.observation()).append(System.lineSeparator());
                    if (dispatchResult.terminable()) {
                        state = MiniAgentState.TERMINATED;
                        executionRecorder.updateThinkActObservation(thinkAct, dispatchResult.observation());
                        executionRecorder.finishThinkAct(thinkAct);
                        return MiniAgentResult.terminated(dispatchResult.finalResult());
                    }
                }

                String observation = observations.toString().trim();
                executionRecorder.updateThinkActObservation(thinkAct, observation);
                executionRecorder.finishThinkAct(thinkAct);
                messages.add(messageBuilder.observationMessage(observation));
            } catch (Exception exception) {
                state = MiniAgentState.FAILED;
                String errorMessage = exception.getMessage() == null ? "Agent failed" : exception.getMessage();
                executionRecorder.updateThinkActObservation(thinkAct, errorMessage);
                executionRecorder.finishThinkAct(thinkAct);
                return MiniAgentResult.failed(errorMessage);
            }
        }

        state = MiniAgentState.FAILED;
        return MiniAgentResult.failed("Agent exceeded max steps");
    }

    private String visibleModelOutput(LlmClientResponse response) {
        if (response.content() != null) {
            return response.content();
        }
        if (response.hasToolCalls()) {
            return "Tool call requested: " + response.toolCalls().stream()
                    .map(ToolCallRequest::toolKey)
                    .toList();
        }
        return "";
    }

    private RunRecordContext toRecordContext(MiniExecutionContext context) {
        return new RunRecordContext(
                context.getRootRunId(),
                context.getParentRunId(),
                context.getCurrentRunId(),
                context.getRunDepth(),
                context.getUserInput(),
                null,
                context.getUserInput()
        );
    }
}
