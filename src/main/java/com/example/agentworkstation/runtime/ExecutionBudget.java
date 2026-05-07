package com.example.agentworkstation.runtime;

import com.example.agentworkstation.exception.ToolNotAllowedException;
import com.example.agentworkstation.recorder.AgentRun;
import com.example.agentworkstation.template.FuncAgentTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ExecutionBudget {

    private final int maxTotalModelCalls;
    private final int maxTotalToolCalls;
    private final int maxRunDepth;
    private final int maxStepCount;
    private final int maxTokensPerRun;

    public ExecutionBudget(
            @Value("${agent-workstation.graph.max-total-model-calls:20}") int maxTotalModelCalls,
            @Value("${agent-workstation.graph.max-total-tool-calls:30}") int maxTotalToolCalls,
            @Value("${agent-workstation.graph.max-run-depth:3}") int maxRunDepth,
            @Value("${agent-workstation.graph.max-step-count:20}") int maxStepCount,
            @Value("${agent-workstation.graph.max-tokens-per-run:0}") int maxTokensPerRun
    ) {
        this.maxTotalModelCalls = Math.max(0, maxTotalModelCalls);
        this.maxTotalToolCalls = Math.max(0, maxTotalToolCalls);
        this.maxRunDepth = Math.max(0, maxRunDepth);
        this.maxStepCount = Math.max(1, maxStepCount);
        this.maxTokensPerRun = Math.max(0, maxTokensPerRun);
    }

    public void assertStepCountAllowed(FuncAgentTemplate template) {
        // 模板步骤数是提交前预算，防止一次 run 编译出过长的 Graph。
        int count = template == null || template.getSteps() == null ? 0 : template.getSteps().size();
        if (count > maxStepCount) {
            throw new ToolNotAllowedException("Max step count exceeded: " + maxStepCount);
        }
    }

    public void assertModelCallAllowed(AgentRun run) {
        // 模型调用预算按 run 累计，包含同一 Graph 中所有 Step 的模型轮次。
        int current = run == null || run.getTotalModelCalls() == null ? 0 : run.getTotalModelCalls();
        if (current >= maxTotalModelCalls) {
            throw new ToolNotAllowedException("Max total model calls exceeded: " + maxTotalModelCalls);
        }
    }

    public void assertToolCallsAllowed(AgentRun run, int requestedToolCalls) {
        // 一轮模型可能返回多个 tool call，因此要用本轮请求数量一起校验。
        int current = run == null || run.getTotalToolCalls() == null ? 0 : run.getTotalToolCalls();
        int requested = Math.max(0, requestedToolCalls);
        if (current + requested > maxTotalToolCalls) {
            throw new ToolNotAllowedException("Max total tool calls exceeded: " + maxTotalToolCalls);
        }
    }

    public int maxTotalModelCalls() {
        return maxTotalModelCalls;
    }

    public int maxTotalToolCalls() {
        return maxTotalToolCalls;
    }

    public int maxRunDepth() {
        return maxRunDepth;
    }

    public int maxStepCount() {
        return maxStepCount;
    }

    public int maxTokensPerRun() {
        return maxTokensPerRun;
    }
}
