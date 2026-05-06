package com.example.minilynxe.agent;

import com.example.minilynxe.orchestration.StepExecutionResult;
import com.example.minilynxe.recorder.StepRunRecord;
import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.template.FuncAgentStep;

/**
 * Legacy agent wrapper for the hand-written MiniAgentLoop.
 * The target runtime is Spring AI Alibaba Agent Framework / Graph.
 */
@Deprecated(since = "0.2.0", forRemoval = true)
public class MiniDynamicAgent {

    private final MiniAgentLoop miniAgentLoop;
    private final int maxStepsPerAgent;

    public MiniDynamicAgent(MiniAgentLoop miniAgentLoop, int maxStepsPerAgent) {
        this.miniAgentLoop = miniAgentLoop;
        this.maxStepsPerAgent = maxStepsPerAgent;
    }

    public StepExecutionResult run(MiniExecutionContext context, FuncAgentStep step, StepRunRecord stepRun) {
        MiniAgentResult result = miniAgentLoop.run(context, step, stepRun, maxStepsPerAgent);
        if (!result.success()) {
            return StepExecutionResult.failed(result.errorMessage());
        }
        if (result.terminated()) {
            return StepExecutionResult.terminated(result.finalResult(), result.finalResult());
        }
        return StepExecutionResult.success(result.content());
    }
}
