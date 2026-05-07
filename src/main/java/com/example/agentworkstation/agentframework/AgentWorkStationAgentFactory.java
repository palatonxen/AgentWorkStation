package com.example.agentworkstation.agentframework;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.hook.modelcalllimit.ModelCallLimitHook;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Component
public class AgentWorkStationAgentFactory {

    private final ChatModel chatModel;

    public AgentWorkStationAgentFactory(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    public ReactAgent createReactAgent(
            String name,
            String instruction,
            String model,
            ToolCallback[] toolCallbacks,
            Map<String, Object> toolContext,
            int maxRounds
    ) {
        List<ToolCallback> tools = toolCallbacks == null ? List.of() : Arrays.asList(toolCallbacks);
        return ReactAgent.builder()
                .name(name)
                .model(chatModel)
                .chatOptions(ToolCallingChatOptions.builder()
                        .model(model)
                        .internalToolExecutionEnabled(false)
                        .build())
                .tools(tools)
                .toolContext(toolContext == null ? Map.of() : toolContext)
                .instruction(instruction)
                .systemPrompt(instruction)
                .returnReasoningContents(false)
                .hooks(ModelCallLimitHook.builder().runLimit(maxRounds).build())
                .build();
    }
}
