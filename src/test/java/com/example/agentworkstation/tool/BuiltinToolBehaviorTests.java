package com.example.agentworkstation.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BuiltinToolBehaviorTests {

    private final CalculatorTools calculatorTools = new CalculatorTools();
    private final JsonTools jsonTools = new JsonTools(new ObjectMapper());
    private final MarkdownTools markdownTools = new MarkdownTools();
    private final ObservationTools observationTools = new ObservationTools();
    private final TerminateTools terminateTools = new TerminateTools();

    @Test
    void calculatorToolEvaluatesArithmeticAndRejectsUnsafeInput() {
        assertThat(calculatorTools.calculatorTool("(12 + 8) * 3 / 5")).isEqualTo("12");
        assertThat(calculatorTools.calculatorTool("-2.5 * 4 + 1")).isEqualTo("-9");

        assertThatThrownBy(() -> calculatorTools.calculatorTool("System.exit(0)"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unsupported characters");
        assertThatThrownBy(() -> calculatorTools.calculatorTool("1 / 0"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Division by zero");
    }

    @Test
    void jsonToolExtractsFirstValidJsonObjectOrArray() {
        assertThat(jsonTools.extractJsonTool("before {\"name\":\"agent\",\"count\":2} after"))
                .isEqualTo("{\"name\":\"agent\",\"count\":2}");
        assertThat(jsonTools.extractJsonTool("noise [1,{\"ok\":true}] tail"))
                .isEqualTo("[1,{\"ok\":true}]");
        assertThat(jsonTools.extractJsonTool("bad {not-json} then {\"ok\":true}"))
                .isEqualTo("{\"ok\":true}");
        assertThat(jsonTools.extractJsonTool("no json here")).isEqualTo("{}");
    }

    @Test
    void markdownToolFormatsTitleAndContent() {
        assertThat(markdownTools.markdownTool(" Summary ", " Body "))
                .isEqualTo("# Summary\n\nBody");
        assertThat(markdownTools.markdownTool(" ", null))
                .isEqualTo("# Result\n\n");
    }

    @Test
    void observationToolReturnsTrimmedVisibleObservation() {
        assertThat(observationTools.observationTool("  observed value  ")).isEqualTo("observed value");
        assertThat(observationTools.observationTool(null)).isEqualTo("");
    }

    @Test
    void terminateToolReturnsFinalAnswerAndRejectsBlankAnswer() {
        Map<String, Object> graphSignal = new LinkedHashMap<>();
        ToolContext toolContext = new ToolContext(Map.of(ToolContextKeys.GRAPH_SIGNAL, graphSignal));

        assertThat(terminateTools.terminateTool("  final answer  ", toolContext)).isEqualTo("final answer");
        assertThatThrownBy(() -> terminateTools.terminateTool(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("finalAnswer is required");
    }
}
