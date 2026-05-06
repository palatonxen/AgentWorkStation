package com.example.minilynxe.runtime;

import com.example.minilynxe.exception.ToolNotAllowedException;
import com.example.minilynxe.publish.PublishedFuncAgent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class RunDepthPolicy {

    private final int maxRunDepth;

    public RunDepthPolicy(@Value("${mini-lynxe.graph.max-run-depth:3}") int maxRunDepth) {
        this.maxRunDepth = Math.max(0, maxRunDepth);
    }

    public void assertAllowed(MiniExecutionContext parent, PublishedFuncAgent target) {
        int parentDepth = parent == null || parent.getRunDepth() == null ? 0 : parent.getRunDepth();
        int childDepth = parentDepth + 1;
        if (childDepth > maxRunDepth) {
            throw new ToolNotAllowedException("Max run depth exceeded: " + maxRunDepth);
        }
        if (isDirectRecursiveCall(parent, target)) {
            throw new ToolNotAllowedException("Direct recursive func-agent call is not allowed: "
                    + target.getServiceGroup() + "." + target.getToolName());
        }
    }

    public int maxRunDepth() {
        return maxRunDepth;
    }

    private boolean isDirectRecursiveCall(MiniExecutionContext parent, PublishedFuncAgent target) {
        if (parent == null || target == null) {
            return false;
        }
        return StringUtils.hasText(parent.getServiceGroup())
                && StringUtils.hasText(parent.getToolName())
                && parent.getServiceGroup().equals(target.getServiceGroup())
                && parent.getToolName().equals(target.getToolName());
    }
}
