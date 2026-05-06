package com.example.minilynxe.runtime;

import com.example.minilynxe.exception.ToolNotAllowedException;
import com.example.minilynxe.publish.PublishedFuncAgent;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RunDepthPolicyTests {

    @Test
    void allowsChildRunWithinMaxDepth() {
        RunDepthPolicy policy = new RunDepthPolicy(3);
        MiniExecutionContext parent = parentContext("writing", "parentTool", 2);
        PublishedFuncAgent target = target("math", "calcAnalysis");

        assertThatCode(() -> policy.assertAllowed(parent, target)).doesNotThrowAnyException();
    }

    @Test
    void rejectsChildRunBeyondMaxDepth() {
        RunDepthPolicy policy = new RunDepthPolicy(3);
        MiniExecutionContext parent = parentContext("writing", "parentTool", 3);
        PublishedFuncAgent target = target("math", "calcAnalysis");

        assertThatThrownBy(() -> policy.assertAllowed(parent, target))
                .isInstanceOf(ToolNotAllowedException.class)
                .hasMessageContaining("Max run depth exceeded");
    }

    @Test
    void rejectsDirectRecursiveCall() {
        RunDepthPolicy policy = new RunDepthPolicy(3);
        MiniExecutionContext parent = parentContext("math", "calcAnalysis", 0);
        PublishedFuncAgent target = target("math", "calcAnalysis");

        assertThatThrownBy(() -> policy.assertAllowed(parent, target))
                .isInstanceOf(ToolNotAllowedException.class)
                .hasMessageContaining("Direct recursive func-agent call");
    }

    private MiniExecutionContext parentContext(String serviceGroup, String toolName, int runDepth) {
        MiniExecutionContext context = new MiniExecutionContext();
        context.setServiceGroup(serviceGroup);
        context.setToolName(toolName);
        context.setRunDepth(runDepth);
        return context;
    }

    private PublishedFuncAgent target(String serviceGroup, String toolName) {
        PublishedFuncAgent agent = new PublishedFuncAgent();
        agent.setServiceGroup(serviceGroup);
        agent.setToolName(toolName);
        return agent;
    }
}
