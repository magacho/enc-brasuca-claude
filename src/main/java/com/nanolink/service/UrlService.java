package com.nanolink.service;

import com.nanolink.config.NanoLinkProperties;
import com.nanolink.domain.UrlEntity;
import com.nanolink.exception.CodeGenerationException;
import com.nanolink.exception.InvalidUrlException;
import com.nanolink.exception.UrlNotFoundException;
import com.nanolink.repository.UrlRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.MalformedURLException;
import java.net.URL;
import java.time.LocalDateTime;

/**
 * Service layer for URL shortening operations.
 *
 * Provides core business logic for:
 * - Shortening URLs with collision retry logic
 * - Retrieving original URLs and incrementing access count
 * - Fetching URL statistics
 *
 * Business Rules (from ADR-005):
 * - RN-001: Unique short codes (handled with retry)
 * - RN-002: Code length of 6 characters (configurable)
 * - RN-003: URL validation (protocol, length)
 * - RN-004: Atomic access count increment
 * - RN-007: Maximum 3 retry attempts for collisions
 *
 * @author Claude Code - @Dev
 * @version 1.0.0
 */
@Service
public class UrlService {

    private static final Logger logger = LoggerFactory.getLogger(UrlService.class);

    private static final int MAX_URL_LENGTH = 2048;

    private final UrlRepository urlRepository;
    private final ShortCodeGenerator codeGenerator;
    private final NanoLinkProperties properties;

    /**
     * Constructor with dependency injection.
     *
     * @param urlRepository the URL repository
     * @param codeGenerator the short code generator
     * @param properties    the application properties
     */
    public UrlService(
        UrlRepository urlRepository,
        ShortCodeGenerator codeGenerator,
        NanoLinkProperties properties
    ) {
        this.urlRepository = urlRepository;
        this.codeGenerator = codeGenerator;
        this.properties = properties;
    }

    /**
     * Shortens a given URL by generating a unique short code.
     *
     * Algorithm (from ADR-005):
     * 1. Validate the original URL
     * 2. Generate a random Base62 code
     * 3. Check if code already exists
     * 4. If collision, retry with exponential backoff (max 3 attempts)
     * 5. Save to database
     *
     * @param originalUrl the original long URL to shorten
     * @return the created UrlEntity with assigned short code
     * @throws InvalidUrlException      if the URL is invalid
     * @throws CodeGenerationException if unable to generate unique code after max retries
     */
    @Transactional
    public UrlEntity shortenUrl(String originalUrl) {
        logger.info("Shortening URL: {}", originalUrl);

        // Validate URL
        validateUrl(originalUrl);

        // Retry logic with exponential backoff
        int maxAttempts = properties.getRetry().getMaxAttempts();
        long backoffMs = properties.getRetry().getBackoffMs();

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            String code = codeGenerator.generate();
            logger.debug("Attempt {}/{}: Generated code: {}", attempt, maxAttempts, code);

            // Check if code already exists
            if (!urlRepository.existsByCode(code)) {
                // Code is unique, create and save entity
                UrlEntity entity = new UrlEntity(code, originalUrl);
                UrlEntity saved = urlRepository.save(entity);
                logger.info("Successfully shortened URL. Code: {}, Original: {}", code, originalUrl);
                return saved;
            }

            // Collision detected
            logger.warn("Collision detected for code: {} (attempt {}/{})", code, attempt, maxAttempts);

            if (attempt < maxAttempts) {
                // Exponential backoff before retry
                try {
                    long sleepTime = backoffMs * (1L << (attempt - 1)); // 50ms, 100ms, 200ms
                    Thread.sleep(sleepTime);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new CodeGenerationException(maxAttempts);
                }
            }
        }

        // All attempts failed
        logger.error("Failed to generate unique code after {} attempts", maxAttempts);
        throw new CodeGenerationException(maxAttempts);
    }

    /**
     * Retrieves the original URL for a given short code and increments access count.
     *
     * This operation is transactional to ensure atomicity.
     * The access count is incremented at the database level for performance.
     *
     * Business Rule: RN-004 - Access count must be incremented atomically
     *
     * @param code the short code
     * @return the original URL
     * @throws UrlNotFoundException if no URL is found for the given code
     */
    @Transactional
    public String getOriginalUrlAndIncrementCount(String code) {
        logger.debug("Retrieving URL for code: {}", code);

        UrlEntity entity = urlRepository.findByCode(code)
            .orElseThrow(() -> {
                logger.warn("URL not found for code: {}", code);
                return new UrlNotFoundException(code);
            });

        // Increment access count atomically at database level
        LocalDateTime now = LocalDateTime.now();
        int updated = urlRepository.incrementAccessCountByCode(code, now);

        if (updated == 0) {
            logger.warn("Failed to increment access count for code: {}", code);
        }

        logger.info("Redirecting to: {} (code: {})", entity.getOriginalUrl(), code);
        return entity.getOriginalUrl();
    }

    /**
     * Retrieves statistics for a given short code.
     *
     * @param code the short code
     * @return the UrlEntity with all statistics
     * @throws UrlNotFoundException if no URL is found for the given code
     */
    @Transactional(readOnly = true)
    public UrlEntity getStats(String code) {
        logger.debug("Fetching stats for code: {}", code);

        return urlRepository.findByCode(code)
            .orElseThrow(() -> {
                logger.warn("URL not found for code: {}", code);
                return new UrlNotFoundException(code);
            });
    }

    /**
     * Validates a URL according to business rules.
     *
     * Validation rules:
     * - Must not be null or blank
     * - Must have valid URL format (protocol://host)
     * - Must have http or https protocol
     * - Must not exceed 2048 characters
     *
     * @param url the URL to validate
     * @throws InvalidUrlException if validation fails
     */
    private void validateUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new InvalidUrlException("URL cannot be null or blank");
        }

        if (url.length() > MAX_URL_LENGTH) {
            throw new InvalidUrlException("URL exceeds maximum length of " + MAX_URL_LENGTH + " characters");
        }

        try {
            URL parsedUrl = new URL(url);
            String protocol = parsedUrl.getProtocol().toLowerCase();

            if (!protocol.equals("http") && !protocol.equals("https")) {
                throw new InvalidUrlException("URL must use HTTP or HTTPS protocol");
            }
        } catch (MalformedURLException e) {
            throw new InvalidUrlException("Invalid URL format: " + e.getMessage(), e);
        }
    }
}
