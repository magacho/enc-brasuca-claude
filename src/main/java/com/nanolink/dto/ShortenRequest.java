package com.nanolink.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for shortening a URL.
 *
 * @author Claude Code - @Dev
 */
public class ShortenRequest {

    @NotBlank(message = "URL is required")
    @Size(max = 2048, message = "URL must not exceed 2048 characters")
    private String originalUrl;

    /**
     * Default constructor for JSON deserialization.
     */
    public ShortenRequest() {
    }

    /**
     * Constructor with original URL.
     *
     * @param originalUrl the URL to shorten
     */
    public ShortenRequest(String originalUrl) {
        this.originalUrl = originalUrl;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public void setOriginalUrl(String originalUrl) {
        this.originalUrl = originalUrl;
    }

    @Override
    public String toString() {
        return "ShortenRequest{originalUrl='" + originalUrl + "'}";
    }
}
