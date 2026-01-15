package com.nanolink.exception;

/**
 * Exception thrown when a URL with the given short code is not found.
 *
 * @author Claude Code - @Dev
 */
public class UrlNotFoundException extends RuntimeException {

    private final String code;

    public UrlNotFoundException(String code) {
        super("URL not found for code: " + code);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
