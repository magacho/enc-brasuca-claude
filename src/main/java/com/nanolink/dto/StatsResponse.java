package com.nanolink.dto;

import java.time.LocalDateTime;

/**
 * Response DTO for URL statistics.
 *
 * @author Claude Code - @Dev
 */
public class StatsResponse {

    private String code;
    private String originalUrl;
    private Long accessCount;
    private LocalDateTime createdAt;
    private LocalDateTime lastAccessedAt;

    /**
     * Default constructor for JSON serialization.
     */
    public StatsResponse() {
    }

    /**
     * Full constructor.
     *
     * @param code            the short code
     * @param originalUrl     the original URL
     * @param accessCount     the number of times accessed
     * @param createdAt       the creation timestamp
     * @param lastAccessedAt  the last access timestamp (may be null)
     */
    public StatsResponse(
        String code,
        String originalUrl,
        Long accessCount,
        LocalDateTime createdAt,
        LocalDateTime lastAccessedAt
    ) {
        this.code = code;
        this.originalUrl = originalUrl;
        this.accessCount = accessCount;
        this.createdAt = createdAt;
        this.lastAccessedAt = lastAccessedAt;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public void setOriginalUrl(String originalUrl) {
        this.originalUrl = originalUrl;
    }

    public Long getAccessCount() {
        return accessCount;
    }

    public void setAccessCount(Long accessCount) {
        this.accessCount = accessCount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getLastAccessedAt() {
        return lastAccessedAt;
    }

    public void setLastAccessedAt(LocalDateTime lastAccessedAt) {
        this.lastAccessedAt = lastAccessedAt;
    }

    @Override
    public String toString() {
        return "StatsResponse{" +
                "code='" + code + '\'' +
                ", originalUrl='" + originalUrl + '\'' +
                ", accessCount=" + accessCount +
                ", createdAt=" + createdAt +
                ", lastAccessedAt=" + lastAccessedAt +
                '}';
    }
}
