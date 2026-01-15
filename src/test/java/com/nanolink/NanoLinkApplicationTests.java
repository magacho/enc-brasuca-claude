package com.nanolink;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Basic integration test to verify that the Spring Boot application context loads successfully.
 *
 * @author Claude Code - @Dev
 */
@SpringBootTest
@ActiveProfiles("test")
class NanoLinkApplicationTests {

    @Test
    void contextLoads() {
        // This test will fail if the application context cannot be loaded
        // It's a basic smoke test to ensure the application starts correctly
    }
}
