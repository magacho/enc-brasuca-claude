package com.nanolink.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration properties for NanoLink application.
 *
 * Maps properties from application.yml under the 'nanolink' prefix.
 *
 * Example configuration:
 * <pre>
 * nanolink:
 *   base-url: http://localhost:8080
 *   short-code:
 *     length: 6
 *     characters: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
 *   retry:
 *     max-attempts: 3
 *     backoff-ms: 50
 * </pre>
 *
 * @author Claude Code - @Dev
 * @version 1.0.0
 */
@Configuration
@ConfigurationProperties(prefix = "nanolink")
public class NanoLinkProperties {

    /**
     * The base URL used for generating shortened URLs.
     * Example: "http://localhost:8080" or "https://nano.link"
     */
    private String baseUrl = "http://localhost:8080";

    /**
     * Short code configuration properties.
     */
    private ShortCode shortCode = new ShortCode();

    /**
     * Retry configuration for collision handling.
     */
    private Retry retry = new Retry();

    // Getters and Setters

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public ShortCode getShortCode() {
        return shortCode;
    }

    public void setShortCode(ShortCode shortCode) {
        this.shortCode = shortCode;
    }

    public Retry getRetry() {
        return retry;
    }

    public void setRetry(Retry retry) {
        this.retry = retry;
    }

    /**
     * Short code generation configuration.
     */
    public static class ShortCode {
        /**
         * Length of generated short codes.
         * Default: 6 characters
         */
        private int length = 6;

        /**
         * Characters used in Base62 encoding.
         * Default: a-z, A-Z, 0-9
         */
        private String characters = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

        public int getLength() {
            return length;
        }

        public void setLength(int length) {
            this.length = length;
        }

        public String getCharacters() {
            return characters;
        }

        public void setCharacters(String characters) {
            this.characters = characters;
        }
    }

    /**
     * Retry configuration for collision handling.
     */
    public static class Retry {
        /**
         * Maximum number of retry attempts when collision occurs.
         * Default: 3 attempts
         */
        private int maxAttempts = 3;

        /**
         * Initial backoff time in milliseconds between retries.
         * Default: 50ms
         */
        private long backoffMs = 50;

        public int getMaxAttempts() {
            return maxAttempts;
        }

        public void setMaxAttempts(int maxAttempts) {
            this.maxAttempts = maxAttempts;
        }

        public long getBackoffMs() {
            return backoffMs;
        }

        public void setBackoffMs(long backoffMs) {
            this.backoffMs = backoffMs;
        }
    }
}
