package com.example.minilynxe;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = "spring.ai.dashscope.api-key=")
class ContextWithoutDashScopeApiKeyTests {

    @Test
    void contextLoadsWithoutRealDashScopeApiKey() {
    }
}
