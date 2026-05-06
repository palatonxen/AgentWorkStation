package com.example.minilynxe.graph;

import com.example.minilynxe.runtime.InvocationSnapshot;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class GraphStateFactory {

    public Map<String, Object> createInitialState(InvocationSnapshot snapshot) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put(GraphStateKeys.RUN_ID, snapshot == null ? null : snapshot.runId());
        state.put(GraphStateKeys.ROOT_RUN_ID, snapshot == null ? null : snapshot.rootRunId());
        state.put(GraphStateKeys.PARENT_RUN_ID, snapshot == null ? null : snapshot.parentRunId());
        state.put(GraphStateKeys.CURRENT_RUN_ID, snapshot == null ? null : snapshot.currentRunId());
        state.put(GraphStateKeys.RUN_DEPTH, snapshot == null ? 0 : snapshot.runDepth());
        state.put(GraphStateKeys.TEMPLATE_ID, snapshot == null ? null : snapshot.templateId());
        state.put(GraphStateKeys.TEMPLATE_NAME, snapshot == null ? null : snapshot.templateName());
        state.put(GraphStateKeys.PUBLISHED_AGENT_ID, snapshot == null ? null : snapshot.publishedAgentId());
        state.put(GraphStateKeys.SERVICE_GROUP, snapshot == null ? null : snapshot.serviceGroup());
        state.put(GraphStateKeys.TOOL_NAME, snapshot == null ? null : snapshot.toolName());
        state.put(GraphStateKeys.USER_INPUT, snapshot == null ? null : snapshot.userInput());
        state.put(GraphStateKeys.INPUT_PARAMS, snapshot == null ? Map.of() : snapshot.inputParams());
        state.put(GraphStateKeys.REQUEST_SOURCE, snapshot == null || snapshot.requestSource() == null
                ? null
                : snapshot.requestSource().name());
        state.put(GraphStateKeys.CONVERSATION_ID, snapshot == null ? null : snapshot.conversationId());
        state.put(GraphStateKeys.UPLOAD_KEY, snapshot == null ? null : snapshot.uploadKey());
        state.put(GraphStateKeys.STEP_RESULTS, new LinkedHashMap<String, Object>());
        state.put(GraphStateKeys.MESSAGES, new ArrayList<>());
        state.put(GraphStateKeys.FINAL_RESULT, null);
        state.put(GraphStateKeys.FINISHED, false);
        state.put(GraphStateKeys.ERROR, null);
        return state;
    }
}
