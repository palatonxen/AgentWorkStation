package com.example.agentworkstation.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApiKeyStartupValidatorTests {

    @Test
    void failsWhenApiKeyIsRequiredAndMissing() {
        ApiKeyStartupValidator validator = new ApiKeyStartupValidator(true, " ");

        assertThatThrownBy(validator::afterPropertiesSet)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(ApiKeyStartupValidator.MISSING_API_KEY_MESSAGE);
    }

    @Test
    void allowsMissingApiKeyWhenRequirementIsDisabled() {
        ApiKeyStartupValidator validator = new ApiKeyStartupValidator(false, " ");

        assertThatCode(validator::afterPropertiesSet).doesNotThrowAnyException();
    }
}
