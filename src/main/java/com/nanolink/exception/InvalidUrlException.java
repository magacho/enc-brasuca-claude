package com.nanolink.exception;

/**
 * Exception thrown when an invalid URL is provided.
 *
 * @author Claude Code - @Dev
 */
public class InvalidUrlException extends RuntimeException {

    public InvalidUrlException(String message) {
        super(message);
    }

    public InvalidUrlException(String message, Throwable cause) {
        super(message, cause);
    }
}
