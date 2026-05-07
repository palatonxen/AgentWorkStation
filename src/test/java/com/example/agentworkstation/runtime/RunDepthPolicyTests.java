package com.example.agentworkstation.runtime;

import com.example.agentworkstation.exception.ToolNotAllowedException;
import com.example.agentworkstation.publish.PublishedFuncAgent;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RunDepthPolicyTests {

    @Test
    void allowsChildRunWithinMaxDepth() {
        RunDepthPolicy policy = new RunDepthPolicy(3);
        AgentExecutionContext parent = parentContext("writing", "parentTool", 2);
        PublishedFuncAgent target = target("math", "calcAnalysis");

        assertThatCode(() -> policy.assertAllowed(parent, target)).doesNotThrowAnyException();
    }

    @Test
    void rejectsChildRunBeyondMaxDepth() {
        RunDepthPolicy policy = new RunDepthPolicy(3);
        AgentExecutionContext parent = parentContext("writing", "parentTool", 3);
        PublishedFuncAgent target = target("math", "calcAnalysis");

        assertThatThrownBy(() -> policy.assertAllowed(parent, target))
                .isInstanceOf(ToolNotAllowedException.class)
                .hasMessageContaining("Max run depth exceeded");
    }

    @Test
    void rejectsDirectRecursiveCall() {
        RunDepthPolicy policy = new RunDepthPolicy(3);
        AgentExecutionContext parent = parentContext("math", "calcAnalysis", 0);
        PublishedFuncAgent target = target("math", "calcAnalysis");

        assertThatThrownBy(() -> policy.assertAllowed(parent, target))
                .isInstanceOf(ToolNotAllowedException.class)
                .hasMessageContaining("Direct recursive func-agent call");
    }

    private AgentExecutionContext parentContext(String serviceGroup, String toolName, int runDepth) {
        AgentExecutionContext context = new AgentExecutionContext();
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
