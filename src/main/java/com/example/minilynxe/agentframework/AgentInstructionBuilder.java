package com.example.minilynxe.agentframework;

import com.example.minilynxe.template.FuncAgentStep;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class AgentInstructionBuilder {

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
        instruction.append("When a tool is needed or explicitly requested, you must call the available tool. ");
        instruction.append("Do not pretend that a tool was called.\n");
        instruction.append("Do not output hidden reasoning chains. Return only concise, visible reasoning if needed and the final answer.\n");
        instruction.append("Do not use or describe any JSON toolCall text protocol. Use native tool calling only.");
        return instruction.toString();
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
}
