package com.example.agentworkstation.runtime;

import com.example.agentworkstation.exception.ToolNotAllowedException;
import com.example.agentworkstation.recorder.AgentRun;
import com.example.agentworkstation.template.FuncAgentStep;
import com.example.agentworkstation.template.FuncAgentTemplate;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExecutionBudgetTests {

    @Test
    void rejectsTemplateBeyondMaxStepCount() {
        ExecutionBudget budget = new ExecutionBudget(10, 10, 3, 1, 0);
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.addStep(step(1));
        template.addStep(step(2));

        assertThatThrownBy(() -> budget.assertStepCountAllowed(template))
                .isInstanceOf(ToolNotAllowedException.class)
                .hasMessageContaining("Max step count exceeded");
    }

    @Test
    void rejectsModelCallBeyondBudget() {
        ExecutionBudget budget = new ExecutionBudget(1, 10, 3, 10, 0);
        AgentRun run = new AgentRun();
        run.setTotalModelCalls(1);

        assertThatThrownBy(() -> budget.assertModelCallAllowed(run))
                .isInstanceOf(ToolNotAllowedException.class)
                .hasMessageContaining("Max total model calls exceeded");
    }

    @Test
    void rejectsToolCallsBeyondBudget() {
        ExecutionBudget budget = new ExecutionBudget(10, 2, 3, 10, 0);
        AgentRun run = new AgentRun();
        run.setTotalToolCalls(1);

        assertThatThrownBy(() -> budget.assertToolCallsAllowed(run, 2))
                .isInstanceOf(ToolNotAllowedException.class)
                .hasMessageContaining("Max total tool calls exceeded");
    }

    @Test
    void allowsCallsWithinBudget() {
        ExecutionBudget budget = new ExecutionBudget(2, 3, 3, 10, 0);
        AgentRun run = new AgentRun();
        run.setTotalModelCalls(1);
        run.setTotalToolCalls(1);

        assertThatCode(() -> budget.assertModelCallAllowed(run)).doesNotThrowAnyException();
        assertThatCode(() -> budget.assertToolCallsAllowed(run, 2)).doesNotThrowAnyException();
    }

    private FuncAgentStep step(int order) {
        FuncAgentStep step = new FuncAgentStep();
        step.setStepOrder(order);
        step.setAgentName("step-" + order);
        step.setInstruction("instruction");
        return step;
    }
}
