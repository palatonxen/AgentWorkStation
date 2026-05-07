package com.example.agentworkstation.graph;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.AsyncNodeAction;
import com.example.agentworkstation.agentframework.AgentInvocationResult;
import com.example.agentworkstation.agentframework.StepAgentFactory;
import com.example.agentworkstation.recorder.AgentRun;
import com.example.agentworkstation.recorder.AgentRunRepository;
import com.example.agentworkstation.recorder.ExecutionRecorder;
import com.example.agentworkstation.recorder.GraphEventRecord;
import com.example.agentworkstation.recorder.RunRecordContext;
import com.example.agentworkstation.recorder.RunStatus;
import com.example.agentworkstation.recorder.StepRunRecord;
import com.example.agentworkstation.recorder.ToolCallRecord;
import com.example.agentworkstation.recorder.ToolCallRecordRepository;
import com.example.agentworkstation.runtime.InvocationSnapshot;
import com.example.agentworkstation.runtime.RequestSource;
import com.example.agentworkstation.template.FuncAgentStep;
import com.example.agentworkstation.template.ToolChoicePolicy;
import com.example.agentworkstation.tool.TerminateTools;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class StepNodeFactory {

    private static final String NODE_EXECUTION_EVENT = "NODE_EXECUTION";

    private final ExecutionRecorder executionRecorder;
    private final AgentRunRepository agentRunRepository;
    private final ToolCallRecordRepository toolCallRecordRepository;
    private final StepAgentFactory stepAgentFactory;
    private final ObjectMapper objectMapper;

    public StepNodeFactory(
            ExecutionRecorder executionRecorder,
            AgentRunRepository agentRunRepository,
            ToolCallRecordRepository toolCallRecordRepository,
            StepAgentFactory stepAgentFactory,
            ObjectMapper objectMapper
    ) {
        this.executionRecorder = executionRecorder;
        this.agentRunRepository = agentRunRepository;
        this.toolCallRecordRepository = toolCallRecordRepository;
        this.stepAgentFactory = stepAgentFactory;
        this.objectMapper = objectMapper;
    }

    public AsyncNodeAction createStepNode(TemplateGraphDefinition definition,
                                          TemplateGraphDefinition.StepNodeDefinition nodeDefinition) {
        return AsyncNodeAction.node_async(state -> executeStepNode(definition, nodeDefinition, state));
    }

    public AsyncNodeAction createFinalNode(TemplateGraphDefinition definition) {
        return AsyncNodeAction.node_async(state -> executeFinalNode(definition, state));
    }

    private Map<String, Object> executeStepNode(
            TemplateGraphDefinition definition,
            TemplateGraphDefinition.StepNodeDefinition nodeDefinition,
            OverAllState state
    ) {
        String nodeId = nodeDefinition.nodeId();
        FuncAgentStep step = nodeDefinition.step();
        GraphEventRecord event = startEvent(definition, nodeId, state);
        try {
            // 前序 Step 如果已经通过 terminateTool 结束 Graph，后续 Step 只记录跳过事件。
            if (state.value(GraphStateKeys.FINISHED, false)) {
                Map<String, Object> delta = Map.of();
                finishEvent(event, delta, state.data(), null);
                return delta;
            }

            InvocationSnapshot snapshot = snapshotFromState(state);
            AgentRun run = ensureRun(snapshot, definition);
            StepRunRecord stepRun = executionRecorder.startStep(
                    run,
                    step,
                    runRecordContext(state)
            );
            Map<String, Object> graphSignal = new LinkedHashMap<>();
            AgentInvocationResult result;
            try {
                // Step node 本身不直接调用模型，而是交给 StepAgentFactory 管理模型、工具和记录。
                result = stepAgentFactory.invokeStepAgent(
                        stepAgentFactory.createStepAgent(step, snapshot),
                        run,
                        stepRun,
                        nodeId,
                        snapshot,
                        nodeInput(state, step),
                        graphSignal
                );
                // requiredToolKeys / toolChoicePolicy 基于真实 ToolCallRecord 校验，不相信模型文本自述。
                validateToolChoicePolicy(step, stepRun);
                executionRecorder.finishStep(stepRun, result.finalText());
            } catch (RuntimeException exception) {
                executionRecorder.failStep(stepRun, messageOf(exception));
                throw exception;
            }

            Map<String, Object> stepResult = new LinkedHashMap<>();
            stepResult.put("nodeId", nodeId);
            stepResult.put("stepId", step.getId());
            stepResult.put("stepOrder", step.getStepOrder());
            stepResult.put("agentName", step.getAgentName());
            stepResult.put("stepRunId", stepRun.getId());
            stepResult.put("modelCalls", result.modelCallCount());
            stepResult.put("toolCalls", result.toolCallCount());
            stepResult.put("result", result.finalText());

            Map<String, Object> stepResultsDelta = new LinkedHashMap<>();
            stepResultsDelta.put(nodeId, stepResult);

            Map<String, Object> message = new LinkedHashMap<>();
            message.put("nodeId", nodeId);
            message.put("content", result.finalText());

            Map<String, Object> delta = new LinkedHashMap<>();
            delta.put(GraphStateKeys.STEP_RESULTS, stepResultsDelta);
            delta.put(GraphStateKeys.MESSAGES, List.of(message));
            // Graph State 只写入本节点 delta，由 Graph Runtime 合并到全局状态。
            if (StringUtils.hasText(result.finalText())) {
                delta.put(GraphStateKeys.FINAL_RESULT, result.finalText());
            }
            if (result.terminableToolCalled()) {
                delta.put(GraphStateKeys.FINISHED, true);
                String terminationFinalAnswer = result.terminationFinalAnswer();
                if (StringUtils.hasText(terminationFinalAnswer)) {
                    delta.put(GraphStateKeys.FINAL_RESULT, terminationFinalAnswer);
                }
            }
            if (Boolean.TRUE.equals(graphSignal.get(GraphStateKeys.FINISHED))) {
                delta.put(GraphStateKeys.FINISHED, true);
            }
            Object signaledFinalResult = graphSignal.get(GraphStateKeys.FINAL_RESULT);
            if (signaledFinalResult != null && StringUtils.hasText(String.valueOf(signaledFinalResult))) {
                delta.put(GraphStateKeys.FINAL_RESULT, String.valueOf(signaledFinalResult));
            }

            finishEvent(event, delta, mergeState(state.data(), delta), null);
            return delta;
        } catch (RuntimeException exception) {
            failEvent(event, Map.of(GraphStateKeys.ERROR, messageOf(exception)), state.data(), exception);
            throw exception;
        }
    }

    private Map<String, Object> executeFinalNode(TemplateGraphDefinition definition, OverAllState state) {
        String nodeId = definition.finalNodeId();
        GraphEventRecord event = startEvent(definition, nodeId, state);
        try {
            String finalResult = finalResult(state);
            Map<String, Object> delta = new LinkedHashMap<>();
            delta.put(GraphStateKeys.FINISHED, true);
            delta.put(GraphStateKeys.FINAL_RESULT, finalResult);
            finishEvent(event, delta, mergeState(state.data(), delta), null);
            return delta;
        } catch (RuntimeException exception) {
            failEvent(event, Map.of(GraphStateKeys.ERROR, messageOf(exception)), state.data(), exception);
            throw exception;
        }
    }

    private GraphEventRecord startEvent(TemplateGraphDefinition definition, String nodeId, OverAllState state) {
        return executionRecorder.startGraphEvent(
                valueAsString(state, GraphStateKeys.RUN_ID),
                definition.graphId(),
                nodeId,
                NODE_EXECUTION_EVENT,
                writeJson(state.data())
        );
    }

    private void finishEvent(GraphEventRecord event,
                             Map<String, Object> delta,
                             Map<String, Object> stateAfter,
                             String checkpointId) {
        executionRecorder.finishGraphEvent(
                event,
                writeJson(delta),
                writeJson(stateAfter),
                checkpointId
        );
    }

    private void failEvent(GraphEventRecord event,
                           Map<String, Object> delta,
                           Map<String, Object> stateAfter,
                           RuntimeException exception) {
        executionRecorder.failGraphEvent(
                event,
                writeJson(delta),
                writeJson(stateAfter),
                messageOf(exception)
        );
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mergeState(Map<String, Object> stateBefore, Map<String, Object> delta) {
        Map<String, Object> stateAfter = new LinkedHashMap<>(stateBefore);
        for (Map.Entry<String, Object> entry : delta.entrySet()) {
            if (GraphStateKeys.STEP_RESULTS.equals(entry.getKey())) {
                Map<String, Object> merged = new LinkedHashMap<>();
                Object current = stateAfter.get(GraphStateKeys.STEP_RESULTS);
                if (current instanceof Map<?, ?> currentMap) {
                    currentMap.forEach((key, value) -> merged.put(String.valueOf(key), value));
                }
                if (entry.getValue() instanceof Map<?, ?> deltaMap) {
                    deltaMap.forEach((key, value) -> merged.put(String.valueOf(key), value));
                }
                stateAfter.put(entry.getKey(), merged);
            } else if (GraphStateKeys.MESSAGES.equals(entry.getKey())) {
                java.util.ArrayList<Object> merged = new java.util.ArrayList<>();
                Object current = stateAfter.get(GraphStateKeys.MESSAGES);
                if (current instanceof List<?> currentList) {
                    merged.addAll(currentList);
                }
                if (entry.getValue() instanceof List<?> deltaList) {
                    merged.addAll(deltaList);
                }
                stateAfter.put(entry.getKey(), merged);
            } else {
                stateAfter.put(entry.getKey(), entry.getValue());
            }
        }
        return stateAfter;
    }

    private String valueAsString(OverAllState state, String key) {
        return state.value(key)
                .map(String::valueOf)
                .orElse(null);
    }

    private AgentRun ensureRun(InvocationSnapshot snapshot, TemplateGraphDefinition definition) {
        String runId = snapshot.runId();
        AgentRun run = StringUtils.hasText(runId)
                ? agentRunRepository.findById(runId).orElse(null)
                : null;
        if (run == null) {
            run = executionRecorder.createPendingRun(snapshot, null, null);
        }
        run.setGraphId(definition.graphId());
        run.setGraphVersion(definition.graphVersion());
        run.setModelProvider("dashscope");
        if (run.getStatus() == RunStatus.PENDING) {
            run = executionRecorder.markRunRunning(run);
        } else {
            run = agentRunRepository.save(run);
        }
        return run;
    }

    @SuppressWarnings("unchecked")
    private InvocationSnapshot snapshotFromState(OverAllState state) {
        Map<String, Object> inputParams = state.value(GraphStateKeys.INPUT_PARAMS)
                .filter(Map.class::isInstance)
                .map(Map.class::cast)
                .map(value -> (Map<String, Object>) value)
                .orElse(Map.of());
        return new InvocationSnapshot(
                valueAsString(state, GraphStateKeys.RUN_ID),
                valueAsString(state, GraphStateKeys.ROOT_RUN_ID),
                valueAsString(state, GraphStateKeys.PARENT_RUN_ID),
                valueAsString(state, GraphStateKeys.CURRENT_RUN_ID),
                state.value(GraphStateKeys.RUN_DEPTH, 0),
                requestSource(valueAsString(state, GraphStateKeys.REQUEST_SOURCE)),
                valueAsString(state, GraphStateKeys.CONVERSATION_ID),
                valueAsString(state, GraphStateKeys.UPLOAD_KEY),
                valueAsString(state, GraphStateKeys.USER_INPUT),
                inputParams,
                valueAsString(state, GraphStateKeys.TEMPLATE_ID),
                valueAsString(state, GraphStateKeys.TEMPLATE_NAME),
                valueAsString(state, GraphStateKeys.PUBLISHED_AGENT_ID),
                valueAsString(state, GraphStateKeys.SERVICE_GROUP),
                valueAsString(state, GraphStateKeys.TOOL_NAME),
                null
        );
    }

    private RequestSource requestSource(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return RequestSource.valueOf(value);
    }

    private RunRecordContext runRecordContext(OverAllState state) {
        return new RunRecordContext(
                valueAsString(state, GraphStateKeys.ROOT_RUN_ID),
                valueAsString(state, GraphStateKeys.PARENT_RUN_ID),
                valueAsString(state, GraphStateKeys.CURRENT_RUN_ID),
                state.value(GraphStateKeys.RUN_DEPTH, 0),
                valueAsString(state, GraphStateKeys.USER_INPUT),
                writeJson(state.value(GraphStateKeys.INPUT_PARAMS).orElse(Map.of())),
                nodeInput(state, null)
        );
    }

    private String nodeInput(OverAllState state, FuncAgentStep step) {
        StringBuilder input = new StringBuilder();
        input.append("User input:\n")
                .append(nullToEmpty(valueAsString(state, GraphStateKeys.USER_INPUT)))
                .append("\n\nCurrent step:\n")
                .append(step == null ? "" : nullToEmpty(step.getInstruction()))
                .append("\n\nPrior step results:\n")
                .append(writeJson(state.value(GraphStateKeys.STEP_RESULTS).orElse(Map.of())));
        return input.toString();
    }

    private String finalResult(OverAllState state) {
        String existing = valueAsString(state, GraphStateKeys.FINAL_RESULT);
        if (StringUtils.hasText(existing)) {
            return existing;
        }
        return "template graph completed";
    }

    private void validateToolChoicePolicy(FuncAgentStep step, StepRunRecord stepRun) {
        ToolChoicePolicy policy = step.getToolChoicePolicy() == null
                ? ToolChoicePolicy.AUTO
                : step.getToolChoicePolicy();
        List<ToolCallRecord> toolCalls = toolCallRecordRepository.findByStepRunIdOrderByCalledAtAsc(stepRun.getId());
        List<String> completedToolKeys = toolCalls.stream()
                .filter(toolCall -> toolCall.getStatus() == RunStatus.COMPLETED)
                .map(ToolCallRecord::getToolKey)
                .toList();
        List<String> requiredToolKeys = step.getRequiredToolKeys() == null ? List.of() : step.getRequiredToolKeys();

        if (policy == ToolChoicePolicy.FORBIDDEN && !toolCalls.isEmpty()) {
            throw new IllegalStateException("Tool policy FORBIDDEN was violated by tool call: "
                    + toolCalls.get(0).getToolKey());
        }
        if (policy == ToolChoicePolicy.REQUIRED_ANY && completedToolKeys.stream().noneMatch(requiredToolKeys::contains)) {
            throw new IllegalStateException("Tool policy REQUIRED_ANY was not satisfied. Required one of: "
                    + requiredToolKeys);
        }
        if (policy == ToolChoicePolicy.REQUIRED_ALL && !completedToolKeys.containsAll(requiredToolKeys)) {
            throw new IllegalStateException("Tool policy REQUIRED_ALL was not satisfied. Required all: "
                    + requiredToolKeys + ", called: " + completedToolKeys);
        }
        if (policy == ToolChoicePolicy.TERMINATE_REQUIRED && !hasCompletedTerminableTool(toolCalls)) {
            throw new IllegalStateException("Tool policy TERMINATE_REQUIRED was not satisfied. "
                    + TerminateTools.TOOL_KEY + " must be called successfully.");
        }
    }

    private boolean hasCompletedTerminableTool(List<ToolCallRecord> toolCalls) {
        return toolCalls.stream()
                .anyMatch(toolCall -> toolCall.getStatus() == RunStatus.COMPLETED
                        && Boolean.TRUE.equals(toolCall.getTerminable()));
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

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
