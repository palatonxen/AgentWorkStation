package com.example.agentworkstation.tooling;

import com.example.agentworkstation.recorder.StepRunRecord;
import com.example.agentworkstation.recorder.ThinkActRecord;
import com.example.agentworkstation.runtime.AgentExecutionContext;
import com.example.agentworkstation.tool.ToolContextKeys;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class ToolContextFactory {

    public ToolContext create(
            AgentExecutionContext context,
            StepRunRecord stepRun,
            ThinkActRecord thinkAct,
            ToolIdentity identity
    ) {
        return create(context, stepRun, thinkAct, identity, null);
    }

    public ToolContext create(
            AgentExecutionContext context,
            StepRunRecord stepRun,
            ThinkActRecord thinkAct,
            ToolIdentity identity,
            Map<String, Object> graphSignal
    ) {
        Map<String, Object> values = new LinkedHashMap<>();
        putIfPresent(values, ToolContextKeys.RUN_ID, context.getRunId());
        putIfPresent(values, ToolContextKeys.ROOT_RUN_ID, context.getRootRunId());
        putIfPresent(values, ToolContextKeys.PARENT_RUN_ID, context.getParentRunId());
        putIfPresent(values, ToolContextKeys.CURRENT_RUN_ID, context.getCurrentRunId());
        putIfPresent(values, ToolContextKeys.RUN_DEPTH, context.getRunDepth());
        putIfPresent(values, ToolContextKeys.STEP_RUN_ID, stepRun == null ? null : stepRun.getId());
        putIfPresent(values, ToolContextKeys.THINK_ACT_RECORD_ID, thinkAct == null ? null : thinkAct.getId());
        putIfPresent(values, ToolContextKeys.REQUEST_SOURCE, context.getRequestSource() == null
                ? null
                : context.getRequestSource().name());
        putIfPresent(values, ToolContextKeys.CONVERSATION_ID, context.getConversationId());
        putIfPresent(values, ToolContextKeys.UPLOAD_KEY, context.getUploadKey());
        putIfPresent(values, ToolContextKeys.PUBLISHED_AGENT_ID, context.getPublishedAgentId());
        putIfPresent(values, ToolContextKeys.SERVICE_GROUP, identity == null ? null : identity.serviceGroup());
        putIfPresent(values, ToolContextKeys.TOOL_NAME, identity == null ? null : identity.toolName());
        putIfPresent(values, ToolContextKeys.GRAPH_SIGNAL, graphSignal);
        return new ToolContext(values);
    }

    private void putIfPresent(Map<String, Object> values, String key, Object value) {
        if (value != null) {
            values.put(key, value);
        }
    }
}
