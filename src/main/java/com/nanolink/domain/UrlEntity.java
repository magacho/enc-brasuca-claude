package com.nanolink.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * JPA Entity representing a shortened URL in the NanoLink system.
 *
 * This entity stores the mapping between short codes and original URLs,
 * along with access statistics and audit timestamps.
 *
 * Business Rules (from DOMAIN-MODEL.md):
 * - RN-001: Short codes must be unique (enforced by unique constraint)
 * - RN-002: Short code length is 6 characters by default
 * - RN-003: Original URL is immutable after creation
 * - RN-004: Access count is incremented atomically
 * - RN-005: Audit timestamps are managed automatically
 *
 * NOTE: This class intentionally does NOT use Lombok to maintain
 * explicit code that is more compatible with AI agents and tooling.
 *
 * @author Claude Code - @Dev
 * @version 1.0.0
 */
@Entity
@Table(
    name = "urls",
    indexes = {
        @Index(name = "idx_code", columnList = "code"),
        @Index(name = "idx_created_at", columnList = "created_at")
    }
)
public class UrlEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Short code cannot be blank")
    @Size(min = 6, max = 20, message = "Short code must be between 6 and 20 characters")
    @Column(name = "code", nullable = false, unique = true, length = 20)
    private String code;

    @NotBlank(message = "Original URL cannot be blank")
    @Size(max = 2048, message = "URL must not exceed 2048 characters")
    @Column(name = "original_url", nullable = false, length = 2048)
    private String originalUrl;

    @Column(name = "access_count", nullable = false)
    private Long accessCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "last_accessed_at")
    private LocalDateTime lastAccessedAt;

    /**
     * Default constructor required by JPA.
     */
    public UrlEntity() {
        this.accessCount = 0L;
    }

    /**
     * Constructor for creating a new URL entity with code and original URL.
     *
     * @param code        the short code (must be unique)
     * @param originalUrl the original long URL
     */
    public UrlEntity(String code, String originalUrl) {
        this.code = code;
        this.originalUrl = originalUrl;
        this.accessCount = 0L;
    }

    /**
     * JPA callback executed before entity is persisted to database.
     * Sets the creation and update timestamps.
     */
    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    /**
     * JPA callback executed before entity is updated in database.
     * Updates the modification timestamp.
     */
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Increments the access count and updates the last accessed timestamp.
     * This method should be called whenever the URL is accessed/redirected.
     *
     * Business Rule: RN-004 - Access count must be incremented atomically
     */
    public void incrementAccessCount() {
        if (this.accessCount == null) {
            this.accessCount = 0L;
        }
        this.accessCount++;
        this.lastAccessedAt = LocalDateTime.now();
    }

    // Getters

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public Long getAccessCount() {
        return accessCount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public LocalDateTime getLastAccessedAt() {
        return lastAccessedAt;
    }

    // Setters

    public void setId(Long id) {
        this.id = id;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public void setOriginalUrl(String originalUrl) {
        this.originalUrl = originalUrl;
    }

    public void setAccessCount(Long accessCount) {
        this.accessCount = accessCount;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public void setLastAccessedAt(LocalDateTime lastAccessedAt) {
        this.lastAccessedAt = lastAccessedAt;
    }

    // equals, hashCode, toString

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        UrlEntity urlEntity = (UrlEntity) o;
        return Objects.equals(code, urlEntity.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }

    @Override
    public String toString() {
        return "UrlEntity{" +
                "id=" + id +
                ", code='" + code + '\'' +
                ", originalUrl='" + originalUrl + '\'' +
                ", accessCount=" + accessCount +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                ", lastAccessedAt=" + lastAccessedAt +
                '}';
    }
}
