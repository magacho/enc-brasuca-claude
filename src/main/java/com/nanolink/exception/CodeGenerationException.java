package com.nanolink.exception;

/**
 * Exception thrown when unable to generate a unique short code after maximum retries.
 *
 * @author Claude Code - @Dev
 */
public class CodeGenerationException extends RuntimeException {

    private final int maxAttempts;

    public CodeGenerationException(int maxAttempts) {
        super("Failed to generate unique short code after " + maxAttempts + " attempts");
        this.maxAttempts = maxAttempts;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }
}
