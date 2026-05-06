package com.example.minilynxe.agentframework;

import com.example.minilynxe.template.FuncAgentStep;
import com.example.minilynxe.template.ToolChoicePolicy;
import com.example.minilynxe.tooling.ToolKeyMapper;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

@Component
public class AgentInstructionBuilder {

    private final ToolKeyMapper toolKeyMapper;

    public AgentInstructionBuilder(ToolKeyMapper toolKeyMapper) {
        this.toolKeyMapper = toolKeyMapper;
    }

    public String build(FuncAgentStep step) {
        StringBuilder instruction = new StringBuilder();
        instruction.append("You are ").append(agentName(step)).append(".\n");
        instruction.append("Follow this step instruction exactly:\n");
        instruction.append(nullToEmpty(step == null ? null : step.getInstruction())).append("\n\n");
        if (StringUtils.hasText(step == null ? null : step.getExpectedOutput())) {
            instruction.append("Expected output:\n")
                    .append(step.getExpectedOutput().trim())
                    .append("\n\n");
        }
        if (StringUtils.hasText(step == null ? null : step.getOutputContractJson())) {
            instruction.append("Output contract:\n")
                    .append(step.getOutputContractJson().trim())
                    .append("\n\n");
        }
        appendToolPolicy(instruction, step);
        instruction.append("When a tool is needed or explicitly requested, you must call the available tool. ");
        instruction.append("Do not pretend that a tool was called.\n");
        instruction.append("Do not output hidden reasoning chains. Return only concise, visible reasoning if needed and the final answer.\n");
        instruction.append("Do not use or describe any JSON toolCall text protocol. Use native tool calling only.");
        return instruction.toString();
    }

    private void appendToolPolicy(StringBuilder instruction, FuncAgentStep step) {
        ToolChoicePolicy policy = step == null || step.getToolChoicePolicy() == null
                ? ToolChoicePolicy.AUTO
                : step.getToolChoicePolicy();
        List<String> requiredToolKeys = step == null || step.getRequiredToolKeys() == null
                ? List.of()
                : step.getRequiredToolKeys();

        instruction.append("Tool policy: ").append(policy.name()).append(".\n");
        if (!requiredToolKeys.isEmpty()) {
            instruction.append("Required tool keys: ").append(requiredToolKeys).append(".\n");
            instruction.append("Required native tool names: ").append(modelToolNames(requiredToolKeys)).append(".\n");
        }

        switch (policy) {
            case REQUIRED_ANY -> instruction.append(
                    "You must use native tool calling for at least one required tool before answering.\n");
            case REQUIRED_ALL -> instruction.append(
                    "You must use native tool calling for every required tool before answering.\n");
            case FORBIDDEN -> instruction.append(
                    "Do not call any tool in this step. Answer directly from the available context.\n");
            case TERMINATE_REQUIRED -> instruction.append(
                    "You must end this step by calling a terminable native tool, such as terminateTool, with the final answer.\n");
            case AUTO -> instruction.append(
                    "You may decide whether a native tool call is needed.\n");
        }
    }

    private String agentName(FuncAgentStep step) {
        if (StringUtils.hasText(step == null ? null : step.getAgentName())) {
            return step.getAgentName().trim();
        }
        return "MiniLynxe Step Agent";
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private List<String> modelToolNames(List<String> toolKeys) {
        return toolKeys.stream()
                .map(this::modelToolName)
                .toList();
    }

    private String modelToolName(String toolKey) {
        try {
            return toolKeyMapper.toModelToolName(toolKey);
        } catch (RuntimeException exception) {
            return toolKey;
        }
    }
}
