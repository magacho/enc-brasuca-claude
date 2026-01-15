package com.nanolink;

import org.springframework.test.context.ActiveProfiles;

/**
 * Base test class for all NanoLink tests.
 * Provides common configuration and utilities for test classes.
 *
 * Usage:
 * - Extend this class for integration tests that need Spring context
 * - Unit tests can use this for @ActiveProfiles annotation
 *
 * @author Claude Code - @QA
 */
@ActiveProfiles("test")
public abstract class BaseTest {

    /**
     * Common setup that runs before each test.
     * Override this method in subclasses if needed.
     */
    protected void setUp() {
        // Common setup logic
    }

    /**
     * Common teardown that runs after each test.
     * Override this method in subclasses if needed.
     */
    protected void tearDown() {
        // Common cleanup logic
    }
}
