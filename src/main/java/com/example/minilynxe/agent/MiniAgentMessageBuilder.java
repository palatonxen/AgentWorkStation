package com.example.minilynxe.agent;

import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.template.FuncAgentStep;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Legacy prompt builder for MiniAgentLoop.
 * New runtime code must build model turns through the Graph/Agent Framework layer.
 */
@Component
@Deprecated(since = "0.2.0", forRemoval = true)
public class MiniAgentMessageBuilder {

    private final ObjectMapper objectMapper;

    public MiniAgentMessageBuilder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<MiniAgentMessage> initialMessages(MiniExecutionContext context, FuncAgentStep step) {
        List<MiniAgentMessage> messages = new ArrayList<>();
        messages.add(new MiniAgentMessage("system", systemPrompt(step)));
        messages.add(new MiniAgentMessage("user", userPrompt(context)));
        return messages;
    }

    public String modelInput(List<MiniAgentMessage> messages) {
        return messages.stream()
                .map(message -> message.role() + ":\n" + message.content())
                .reduce((left, right) -> left + "\n\n" + right)
                .orElse("");
    }

    public MiniAgentMessage observationMessage(String observation) {
        return new MiniAgentMessage("user", "observation:\n" + (observation == null ? "" : observation));
    }

    private String systemPrompt(FuncAgentStep step) {
        return """
                You are a Mini-Lynxe workflow step agent.
                Agent name: %s
                Step order: %s
                Step task: %s
                Expected output: %s
                Allowed tools: %s

                Rules:
                - Focus only on the current step.
                - If the step can be completed without a tool, answer directly with the visible step result.
                - Use a tool only when it is necessary and the tool key is listed in Allowed tools.
                - Do not call observationTool unless you provide a non-empty "observation" argument.
                - Do not repeat the same tool call with the same arguments.
                - If terminateTool is allowed and the final workflow answer is ready, call terminateTool.
                - Do not expose private reasoning or internal implementation details.

                Tool calls are handled by the runtime. Do not emit JSON tool-call text.
                """.formatted(
                nullToEmpty(step.getAgentName()),
                step.getStepOrder() == null ? "" : step.getStepOrder().toString(),
                nullToEmpty(step.getInstruction()),
                nullToEmpty(step.getExpectedOutput()),
                step.getAllowedToolKeys() == null ? "[]" : step.getAllowedToolKeys()
        );
    }

    private String userPrompt(MiniExecutionContext context) {
        return """
                userInput:
                %s

                inputParams:
                %s

                previousStepResults:
                %s

                runId:
                %s

                requestSource:
                %s

                conversationId:
                %s
                """.formatted(
                nullToEmpty(context.getUserInput()),
                writeMap(context.getInputParams()),
                writeMap(context.getPreviousStepResults()),
                nullToEmpty(context.getRunId()),
                context.getRequestSource() == null ? "" : context.getRequestSource().name(),
                nullToEmpty(context.getConversationId())
        );
    }

    private String writeMap(Map<?, ?> value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JsonProcessingException exception) {
            return "{}";
        }
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
