package com.example.agentworkstation.tool;

import com.example.agentworkstation.exception.ToolNotFoundException;
import com.example.agentworkstation.tooling.FuncAgentToolCallback;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class ToolRegistryTests {

    @Autowired
    private ToolRegistry toolRegistry;

    @Autowired
    private CalculatorTools calculatorTools;

    @Test
    void listToolsContainsBuiltInTools() {
        assertThat(toolRegistry.listTools())
                .extracting(ToolDescriptor::toolKey)
                .contains(
                        ObservationTools.TOOL_KEY,
                        MarkdownTools.TOOL_KEY,
                        JsonTools.TOOL_KEY,
                        CalculatorTools.TOOL_KEY,
                        TerminateTools.TOOL_KEY,
                        FuncAgentToolCallback.TOOL_KEY
                );
    }

    @Test
    void getDescriptorReturnsToolCallbackMetadata() {
        ToolDescriptor descriptor = toolRegistry.getDescriptor(CalculatorTools.TOOL_KEY);

        assertThat(descriptor.toolKey()).isEqualTo(CalculatorTools.TOOL_KEY);
        assertThat(descriptor.serviceGroup()).isEqualTo("builtin");
        assertThat(descriptor.toolName()).isEqualTo("calculatorTool");
        assertThat(descriptor.enabled()).isTrue();
    }

    @Test
    void validateAllowedToolKeysRejectsUnknownTools() {
        assertThatThrownBy(() -> toolRegistry.validateAllowedToolKeys(List.of("unknown.tool")))
                .isInstanceOf(ToolNotFoundException.class)
                .hasMessageContaining("Unknown toolKey");
    }

    @Test
    void existsChecksRegisteredToolKeys() {
        assertThat(toolRegistry.exists(CalculatorTools.TOOL_KEY)).isTrue();
        assertThat(toolRegistry.exists("unknown.tool")).isFalse();
    }

    @Test
    void isAllowedChecksWhitelistAndRegistry() {
        List<String> allowedToolKeys = List.of(CalculatorTools.TOOL_KEY);

        assertThat(toolRegistry.isAllowed(CalculatorTools.TOOL_KEY, allowedToolKeys)).isTrue();
        assertThat(toolRegistry.isAllowed(ObservationTools.TOOL_KEY, allowedToolKeys)).isFalse();
        assertThat(toolRegistry.isAllowed("unknown.tool", allowedToolKeys)).isFalse();
    }

    @Test
    void calculatorToolComputesSafeExpressions() {
        assertThat(calculatorTools.calculatorTool("1 + 2 * 3")).isEqualTo("7");
        assertThat(calculatorTools.calculatorTool("(10 - 4) / 2")).isEqualTo("3");
        assertThat(calculatorTools.calculatorTool("2.5 * 4")).isEqualTo("10");
    }

    @Test
    void calculatorToolRejectsDangerousInput() {
        assertThatThrownBy(() -> calculatorTools.calculatorTool("java.lang.Runtime.getRuntime().exec('calc')"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unsupported characters");
    }

    @Test
    void calculatorToolRejectsDivisionByZero() {
        assertThatThrownBy(() -> calculatorTools.calculatorTool("1 / 0"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Division by zero");
    }
}
