package com.nanolink.fixtures;

import com.nanolink.domain.UrlEntity;

import java.time.LocalDateTime;

/**
 * Test builder for UrlEntity.
 * Provides fluent API for creating test data with sensible defaults.
 *
 * Example usage:
 * <pre>
 * UrlEntity entity = new UrlEntityTestBuilder()
 *     .withCode("abc123")
 *     .withOriginalUrl("https://example.com")
 *     .withAccessCount(42L)
 *     .build();
 * </pre>
 *
 * @author Claude Code - @QA
 */
public class UrlEntityTestBuilder {

    private String code = "test123";
    private String originalUrl = "https://example.com/test";
    private Long accessCount = 0L;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();
    private LocalDateTime lastAccessedAt = null;

    public UrlEntityTestBuilder withCode(String code) {
        this.code = code;
        return this;
    }

    public UrlEntityTestBuilder withOriginalUrl(String originalUrl) {
        this.originalUrl = originalUrl;
        return this;
    }

    public UrlEntityTestBuilder withAccessCount(Long accessCount) {
        this.accessCount = accessCount;
        return this;
    }

    public UrlEntityTestBuilder withCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
        return this;
    }

    public UrlEntityTestBuilder withUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
        return this;
    }

    public UrlEntityTestBuilder withLastAccessedAt(LocalDateTime lastAccessedAt) {
        this.lastAccessedAt = lastAccessedAt;
        return this;
    }

    public UrlEntityTestBuilder withPopularStats() {
        this.accessCount = 1000L;
        this.lastAccessedAt = LocalDateTime.now();
        return this;
    }

    public UrlEntityTestBuilder withNeverAccessed() {
        this.accessCount = 0L;
        this.lastAccessedAt = null;
        return this;
    }

    public UrlEntity build() {
        UrlEntity entity = new UrlEntity(code, originalUrl);
        entity.setAccessCount(accessCount);
        entity.setCreatedAt(createdAt);
        entity.setUpdatedAt(updatedAt);
        entity.setLastAccessedAt(lastAccessedAt);
        return entity;
    }
}
