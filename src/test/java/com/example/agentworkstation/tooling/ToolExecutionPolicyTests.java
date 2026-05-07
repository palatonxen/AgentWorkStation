package com.example.agentworkstation.tooling;

import com.example.agentworkstation.exception.ToolNotAllowedException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ToolExecutionPolicyTests {

    @Test
    void allowsWhitelistedModelToolName() {
        AgentToolCallbackRegistry registry = mock(AgentToolCallbackRegistry.class);
        ToolIdentity identity = identity("builtin.calculatorTool", "calculatorTool");
        when(registry.isAllowedByModelToolName("calculatorTool", List.of("builtin.calculatorTool"))).thenReturn(true);
        when(registry.identityByModelToolName("calculatorTool")).thenReturn(identity);

        ToolExecutionPolicy policy = new ToolExecutionPolicy(registry, "");

        assertThatCode(() -> policy.assertAllowedByModelToolName("calculatorTool", List.of("builtin.calculatorTool")))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsUnauthorizedModelToolName() {
        AgentToolCallbackRegistry registry = mock(AgentToolCallbackRegistry.class);
        when(registry.isAllowedByModelToolName("terminateTool", List.of("builtin.calculatorTool"))).thenReturn(false);

        ToolExecutionPolicy policy = new ToolExecutionPolicy(registry, "");

        assertThatThrownBy(() -> policy.assertAllowedByModelToolName("terminateTool", List.of("builtin.calculatorTool")))
                .isInstanceOf(ToolNotAllowedException.class)
                .hasMessageContaining("Tool is not allowed");
    }

    @Test
    void rejectsDeniedToolKeyEvenWhenWhitelisted() {
        AgentToolCallbackRegistry registry = mock(AgentToolCallbackRegistry.class);
        ToolIdentity identity = identity("builtin.calculatorTool", "calculatorTool");
        when(registry.isAllowedByModelToolName("calculatorTool", List.of("builtin.calculatorTool"))).thenReturn(true);
        when(registry.identityByModelToolName("calculatorTool")).thenReturn(identity);

        ToolExecutionPolicy policy = new ToolExecutionPolicy(registry, "builtin.calculatorTool");

        assertThatThrownBy(() -> policy.assertAllowedByModelToolName("calculatorTool", List.of("builtin.calculatorTool")))
                .isInstanceOf(ToolNotAllowedException.class)
                .hasMessageContaining("Dangerous tool is denied");
    }

    @Test
    void rejectsDeniedAllowedToolKeysBeforeExecution() {
        AgentToolCallbackRegistry registry = mock(AgentToolCallbackRegistry.class);
        ToolExecutionPolicy policy = new ToolExecutionPolicy(registry, "builtin.calculatorTool");

        assertThatThrownBy(() -> policy.assertAllowedToolKeys(List.of("builtin.calculatorTool")))
                .isInstanceOf(ToolNotAllowedException.class)
                .hasMessageContaining("Dangerous tool is denied");
    }

    private ToolIdentity identity(String toolKey, String modelToolName) {
        return new ToolIdentity(toolKey, modelToolName, "builtin", modelToolName, "test", false, true);
    }
}
