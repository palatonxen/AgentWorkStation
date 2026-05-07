package com.example.agentworkstation.runtime;

import com.example.agentworkstation.exception.ToolNotAllowedException;
import com.example.agentworkstation.publish.PublishedFuncAgent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class RunDepthPolicy {

    private final int maxRunDepth;

    public RunDepthPolicy(@Value("${agent-workstation.graph.max-run-depth:3}") int maxRunDepth) {
        this.maxRunDepth = Math.max(0, maxRunDepth);
    }

    public void assertAllowed(AgentExecutionContext parent, PublishedFuncAgent target) {
        // 子 Agent 调用会增加 runDepth，超过上限会拒绝，避免 Agent 互相调用失控。
        int parentDepth = parent == null || parent.getRunDepth() == null ? 0 : parent.getRunDepth();
        int childDepth = parentDepth + 1;
        if (childDepth > maxRunDepth) {
            throw new ToolNotAllowedException("Max run depth exceeded: " + maxRunDepth);
        }
        // 直接递归最容易形成无限循环，因此即使未超过深度也立即拒绝。
        if (isDirectRecursiveCall(parent, target)) {
            throw new ToolNotAllowedException("Direct recursive func-agent call is not allowed: "
                    + target.getServiceGroup() + "." + target.getToolName());
        }
    }

    public int maxRunDepth() {
        return maxRunDepth;
    }

    private boolean isDirectRecursiveCall(AgentExecutionContext parent, PublishedFuncAgent target) {
        if (parent == null || target == null) {
            return false;
        }
        return StringUtils.hasText(parent.getServiceGroup())
                && StringUtils.hasText(parent.getToolName())
                && parent.getServiceGroup().equals(target.getServiceGroup())
                && parent.getToolName().equals(target.getToolName());
    }
}
