package com.nanolink.dto;

import java.time.LocalDateTime;

/**
 * Response DTO for URL shortening operation.
 *
 * @author Claude Code - @Dev
 */
public class ShortenResponse {

    private String code;
    private String shortUrl;
    private String originalUrl;
    private LocalDateTime createdAt;

    /**
     * Default constructor for JSON serialization.
     */
    public ShortenResponse() {
    }

    /**
     * Full constructor.
     *
     * @param code        the short code
     * @param shortUrl    the complete shortened URL
     * @param originalUrl the original long URL
     * @param createdAt   the creation timestamp
     */
    public ShortenResponse(String code, String shortUrl, String originalUrl, LocalDateTime createdAt) {
        this.code = code;
        this.shortUrl = shortUrl;
        this.originalUrl = originalUrl;
        this.createdAt = createdAt;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getShortUrl() {
        return shortUrl;
    }

    public void setShortUrl(String shortUrl) {
        this.shortUrl = shortUrl;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public void setOriginalUrl(String originalUrl) {
        this.originalUrl = originalUrl;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return "ShortenResponse{" +
                "code='" + code + '\'' +
                ", shortUrl='" + shortUrl + '\'' +
                ", originalUrl='" + originalUrl + '\'' +
                ", createdAt=" + createdAt +
                '}';
    }
}
