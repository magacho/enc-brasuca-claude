package com.nanolink.fixtures;

/**
 * Factory class for creating common test data.
 * Provides static methods for generating test URLs, codes, etc.
 *
 * @author Claude Code - @QA
 */
public class TestDataFactory {

    private TestDataFactory() {
        // Utility class
    }

    // Common test URLs
    public static final String VALID_URL_1 = "https://example.com/very-long-url-path";
    public static final String VALID_URL_2 = "https://github.com/user/repo/issues/123";
    public static final String VALID_URL_3 = "https://www.google.com/search?q=test";

    // Common test codes
    public static final String VALID_CODE_1 = "abc123";
    public static final String VALID_CODE_2 = "xyz789";
    public static final String VALID_CODE_3 = "def456";

    // Invalid test data
    public static final String INVALID_URL_NO_PROTOCOL = "example.com";
    public static final String INVALID_URL_EMPTY = "";
    public static final String INVALID_CODE_TOO_SHORT = "ab";
    public static final String INVALID_CODE_SPECIAL_CHARS = "abc-123";

    /**
     * Generate a URL with specified length.
     *
     * @param length desired length of the URL
     * @return URL string of approximately the specified length
     */
    public static String generateLongUrl(int length) {
        StringBuilder url = new StringBuilder("https://example.com/");
        int remainingLength = length - url.length();

        for (int i = 0; i < remainingLength; i++) {
            url.append("a");
        }

        return url.toString();
    }

    /**
     * Generate a valid Base62 code of specified length.
     *
     * @param length desired length of the code
     * @return valid Base62 code
     */
    public static String generateValidCode(int length) {
        String base62Chars = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
        StringBuilder code = new StringBuilder();

        for (int i = 0; i < length; i++) {
            int index = (int) (Math.random() * base62Chars.length());
            code.append(base62Chars.charAt(index));
        }

        return code.toString();
    }
}
