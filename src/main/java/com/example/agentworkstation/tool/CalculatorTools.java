package com.example.agentworkstation.tool;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class CalculatorTools {

    public static final String TOOL_KEY = "builtin.calculatorTool";

    private static final String ALLOWED_EXPRESSION = "[0-9+\\-*/().\\s]+";

    @Tool(name = "calculatorTool", description = "Calculate a safe arithmetic expression with +, -, *, / and parentheses.")
    public String calculatorTool(String expression, ToolContext toolContext) {
        return calculatorTool(expression);
    }

    public String calculatorTool(String expression) {
        if (expression == null || expression.isBlank()) {
            throw new IllegalArgumentException("Expression is required");
        }
        if (!expression.matches(ALLOWED_EXPRESSION)) {
            throw new IllegalArgumentException("Expression contains unsupported characters");
        }

        ExpressionParser parser = new ExpressionParser(expression);
        double result = parser.parse();
        if (!Double.isFinite(result)) {
            throw new IllegalArgumentException("Expression result is not finite");
        }
        if (Math.abs(result) == 0d) {
            result = 0d;
        }
        return BigDecimal.valueOf(result).stripTrailingZeros().toPlainString();
    }

    private static final class ExpressionParser {

        private final String expression;
        private int index;

        private ExpressionParser(String expression) {
            this.expression = expression;
        }

        private double parse() {
            double value = parseExpression();
            skipWhitespace();
            if (index != expression.length()) {
                throw new IllegalArgumentException("Unexpected token at position " + index);
            }
            return value;
        }

        private double parseExpression() {
            double value = parseTerm();
            while (true) {
                skipWhitespace();
                if (match('+')) {
                    value += parseTerm();
                } else if (match('-')) {
                    value -= parseTerm();
                } else {
                    return value;
                }
            }
        }

        private double parseTerm() {
            double value = parseFactor();
            while (true) {
                skipWhitespace();
                if (match('*')) {
                    value *= parseFactor();
                } else if (match('/')) {
                    double divisor = parseFactor();
                    if (divisor == 0d) {
                        throw new IllegalArgumentException("Division by zero is not allowed");
                    }
                    value /= divisor;
                } else {
                    return value;
                }
            }
        }

        private double parseFactor() {
            skipWhitespace();
            if (match('+')) {
                return parseFactor();
            }
            if (match('-')) {
                return -parseFactor();
            }
            if (match('(')) {
                double value = parseExpression();
                skipWhitespace();
                if (!match(')')) {
                    throw new IllegalArgumentException("Missing closing parenthesis");
                }
                return value;
            }
            return parseNumber();
        }

        private double parseNumber() {
            skipWhitespace();
            int start = index;
            boolean hasDigit = false;
            boolean hasDot = false;
            while (index < expression.length()) {
                char current = expression.charAt(index);
                if (Character.isDigit(current)) {
                    hasDigit = true;
                    index++;
                } else if (current == '.' && !hasDot) {
                    hasDot = true;
                    index++;
                } else {
                    break;
                }
            }
            if (!hasDigit) {
                throw new IllegalArgumentException("Number expected at position " + start);
            }
            return Double.parseDouble(expression.substring(start, index));
        }

        private boolean match(char expected) {
            if (index < expression.length() && expression.charAt(index) == expected) {
                index++;
                return true;
            }
            return false;
        }

        private void skipWhitespace() {
            while (index < expression.length() && Character.isWhitespace(expression.charAt(index))) {
                index++;
            }
        }
    }
}
