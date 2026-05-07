package com.example.agentworkstation.graph;

import com.example.agentworkstation.runtime.InvocationSnapshot;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class GraphStateFactory {

    public Map<String, Object> createInitialState(InvocationSnapshot snapshot) {
        // InvocationSnapshot 是提交 run 时固化的输入快照；Graph State 是执行时的可变状态。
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
        // 以下字段由 Step node 逐步写入，详情页依赖它们还原执行过程。
        state.put(GraphStateKeys.STEP_RESULTS, new LinkedHashMap<String, Object>());
        state.put(GraphStateKeys.MESSAGES, new ArrayList<>());
        state.put(GraphStateKeys.FINAL_RESULT, null);
        state.put(GraphStateKeys.FINISHED, false);
        state.put(GraphStateKeys.ERROR, null);
        return state;
    }
}
