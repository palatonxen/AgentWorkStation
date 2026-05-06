package com.example.minilynxe.orchestration;

import com.example.minilynxe.agent.MiniAgentLoop;
import com.example.minilynxe.agent.MiniDynamicAgent;
import com.example.minilynxe.template.FuncAgentStep;
import org.springframework.stereotype.Component;

/**
 * Legacy factory for MiniDynamicAgent.
 * Kept as a compatibility bridge until AgentOrchestrator delegates to Graph runtime.
 */
@Component
@Deprecated(since = "0.2.0", forRemoval = true)
public class MiniDynamicAgentFactory {

    private final MiniAgentLoop miniAgentLoop;

    public MiniDynamicAgentFactory(MiniAgentLoop miniAgentLoop) {
        this.miniAgentLoop = miniAgentLoop;
    }

    public MiniDynamicAgent createAgent(FuncAgentStep step) {
        int maxStepsPerAgent = step.getTemplate() == null || step.getTemplate().getMaxStepsPerAgent() == null
                ? 3
                : step.getTemplate().getMaxStepsPerAgent();
        return new MiniDynamicAgent(miniAgentLoop, maxStepsPerAgent);
    }
}
