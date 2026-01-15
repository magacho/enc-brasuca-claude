package com.nanolink.controller;

import com.nanolink.config.NanoLinkProperties;
import com.nanolink.domain.UrlEntity;
import com.nanolink.dto.ShortenRequest;
import com.nanolink.dto.ShortenResponse;
import com.nanolink.dto.StatsResponse;
import com.nanolink.service.UrlService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.view.RedirectView;

import java.net.URI;

/**
 * REST Controller for URL shortening operations.
 *
 * Endpoints:
 * - POST /api/shorten - Create a shortened URL
 * - GET /{code} - Redirect to original URL
 * - GET /api/stats/{code} - Get URL statistics
 *
 * @author Claude Code - @Dev
 * @version 1.0.0
 */
@RestController
public class UrlController {

    private static final Logger logger = LoggerFactory.getLogger(UrlController.class);

    private final UrlService urlService;
    private final NanoLinkProperties properties;

    /**
     * Constructor with dependency injection.
     *
     * @param urlService the URL service
     * @param properties the application properties
     */
    public UrlController(UrlService urlService, NanoLinkProperties properties) {
        this.urlService = urlService;
        this.properties = properties;
    }

    /**
     * Shortens a URL and returns the shortened version.
     *
     * POST /api/shorten
     * Content-Type: application/json
     * Body: {"originalUrl": "https://example.com/very-long-url"}
     *
     * Response:
     * Status: 201 Created
     * Location: http://localhost:8080/abc123
     * Body: {
     *   "code": "abc123",
     *   "shortUrl": "http://localhost:8080/abc123",
     *   "originalUrl": "https://example.com/very-long-url",
     *   "createdAt": "2024-01-15T12:00:00"
     * }
     *
     * @param request the shorten request containing originalUrl
     * @return the shortened URL response
     */
    @PostMapping("/api/shorten")
    public ResponseEntity<ShortenResponse> shortenUrl(@Valid @RequestBody ShortenRequest request) {
        logger.info("POST /api/shorten - originalUrl: {}", request.getOriginalUrl());

        UrlEntity entity = urlService.shortenUrl(request.getOriginalUrl());

        String shortUrl = properties.getBaseUrl() + "/" + entity.getCode();

        ShortenResponse response = new ShortenResponse(
            entity.getCode(),
            shortUrl,
            entity.getOriginalUrl(),
            entity.getCreatedAt()
        );

        URI location = URI.create(shortUrl);

        return ResponseEntity
            .created(location)
            .body(response);
    }

    /**
     * Redirects to the original URL for a given short code.
     *
     * GET /{code}
     *
     * Response:
     * Status: 302 Found
     * Location: https://example.com/very-long-url
     *
     * Note: Uses 302 (temporary redirect) instead of 301 (permanent redirect)
     * to allow for future changes to the URL mapping.
     *
     * @param code the short code
     * @return redirect view to original URL
     */
    @GetMapping("/{code}")
    public RedirectView redirect(@PathVariable String code) {
        logger.info("GET /{} - Redirecting", code);

        String originalUrl = urlService.getOriginalUrlAndIncrementCount(code);

        RedirectView redirectView = new RedirectView();
        redirectView.setUrl(originalUrl);
        redirectView.setStatusCode(HttpStatus.FOUND); // 302

        return redirectView;
    }

    /**
     * Retrieves statistics for a shortened URL.
     *
     * GET /api/stats/{code}
     *
     * Response:
     * Status: 200 OK
     * Body: {
     *   "code": "abc123",
     *   "originalUrl": "https://example.com/very-long-url",
     *   "accessCount": 42,
     *   "createdAt": "2024-01-15T12:00:00",
     *   "lastAccessedAt": "2024-01-15T15:30:00"
     * }
     *
     * @param code the short code
     * @return the statistics response
     */
    @GetMapping("/api/stats/{code}")
    public ResponseEntity<StatsResponse> getStats(@PathVariable String code) {
        logger.info("GET /api/stats/{}", code);

        UrlEntity entity = urlService.getStats(code);

        StatsResponse response = new StatsResponse(
            entity.getCode(),
            entity.getOriginalUrl(),
            entity.getAccessCount(),
            entity.getCreatedAt(),
            entity.getLastAccessedAt()
        );

        return ResponseEntity.ok(response);
    }
}
