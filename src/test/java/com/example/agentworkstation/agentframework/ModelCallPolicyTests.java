package com.example.agentworkstation.agentframework;

import com.example.agentworkstation.exception.ToolNotAllowedException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModelCallPolicyTests {

    @Test
    void usesDefaultModelWhenStepModelNameIsBlank() {
        ModelCallPolicy policy = new ModelCallPolicy(new AgentRuntimeProperties("qwen-plus", "qwen-plus,qwen-max", 4));

        assertThat(policy.resolveModel(" ")).isEqualTo("qwen-plus");
    }

    @Test
    void allowsConfiguredModelName() {
        ModelCallPolicy policy = new ModelCallPolicy(new AgentRuntimeProperties("qwen-plus", "qwen-plus,qwen-max", 4));

        assertThat(policy.resolveModel("qwen-max")).isEqualTo("qwen-max");
    }

    @Test
    void rejectsModelNameOutsideAllowList() {
        ModelCallPolicy policy = new ModelCallPolicy(new AgentRuntimeProperties("qwen-plus", "qwen-plus", 4));

        assertThatThrownBy(() -> policy.resolveModel("unapproved-model"))
                .isInstanceOf(ToolNotAllowedException.class)
                .hasMessageContaining("Model is not allowed");
    }
}
