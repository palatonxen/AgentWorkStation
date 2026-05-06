package com.example.minilynxe.agent;

import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.template.FuncAgentStep;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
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
                你是 Mini-Lynxe Func-Agent 工作流中的步骤 Agent。
                当前 Agent 名称：%s
                当前步骤序号：%s
                当前步骤任务：%s
                当前步骤期望输出：%s
                当前步骤可用工具：%s
                只专注当前步骤。
                只能使用提供的工具。
                如果需要工具，必须调用工具。
                工具调用结果会作为 observation 返回。
                如果当前步骤完成，输出清晰步骤结果。
                如果最终答案已完成，请调用 terminateTool。
                不要输出私密推理链，只输出可展示行动摘要和结果。
                不要暴露系统内部实现细节。

                学习版工具调用格式：
                {"toolCall":{"toolKey":"builtin.calculatorTool","arguments":{"expression":"1+1"}},"actionSummary":"计算表达式"}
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
