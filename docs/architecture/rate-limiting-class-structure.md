# Rate Limiting - Detailed Class Structure

This document provides the complete class structure for implementing the rate limiting system as defined in ADR-001.

## Package: com.nanolink.config

### RateLimitProperties.java
```java
package com.nanolink.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Configuration properties for rate limiting.
 * Binds to nanolink.rate-limit.* properties in application.yml
 */
@Component
@ConfigurationProperties(prefix = "nanolink.rate-limit")
public class RateLimitProperties {

    private boolean enabled = true;
    private int maxRequestsPerSecond = 5;
    private Strategy strategy = Strategy.SLIDING_WINDOW;
    private List<String> whitelist = new ArrayList<>();
    private CacheProperties cache = new CacheProperties();

    // Getters and setters (explicit, no Lombok)
    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getMaxRequestsPerSecond() {
        return maxRequestsPerSecond;
    }

    public void setMaxRequestsPerSecond(int maxRequestsPerSecond) {
        this.maxRequestsPerSecond = maxRequestsPerSecond;
    }

    public Strategy getStrategy() {
        return strategy;
    }

    public void setStrategy(Strategy strategy) {
        this.strategy = strategy;
    }

    public List<String> getWhitelist() {
        return whitelist;
    }

    public void setWhitelist(List<String> whitelist) {
        this.whitelist = whitelist;
    }

    public CacheProperties getCache() {
        return cache;
    }

    public void setCache(CacheProperties cache) {
        this.cache = cache;
    }

    public enum Strategy {
        SLIDING_WINDOW,
        FIXED_WINDOW
    }

    public static class CacheProperties {
        private int maxSize = 10000;
        private Duration expireAfterWrite = Duration.ofSeconds(5);

        public int getMaxSize() {
            return maxSize;
        }

        public void setMaxSize(int maxSize) {
            this.maxSize = maxSize;
        }

        public Duration getExpireAfterWrite() {
            return expireAfterWrite;
        }

        public void setExpireAfterWrite(Duration expireAfterWrite) {
            this.expireAfterWrite = expireAfterWrite;
        }
    }
}
```

### RateLimitConfiguration.java
```java
package com.nanolink.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.nanolink.ratelimit.domain.RequestWindow;
import com.nanolink.ratelimit.service.IpRequestTracker;
import com.nanolink.ratelimit.service.RateLimiterService;
import com.nanolink.ratelimit.service.WhitelistService;
import com.nanolink.ratelimit.strategy.FixedWindowStrategy;
import com.nanolink.ratelimit.strategy.RateLimitStrategy;
import com.nanolink.ratelimit.strategy.SlidingWindowStrategy;
import com.nanolink.metrics.RateLimitMetrics;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring configuration for rate limiting components.
 */
@Configuration
@ConditionalOnProperty(name = "nanolink.rate-limit.enabled", havingValue = "true", matchIfMissing = true)
public class RateLimitConfiguration {

    @Bean
    public Cache<String, RequestWindow> rateLimitCache(RateLimitProperties properties) {
        return Caffeine.newBuilder()
            .maximumSize(properties.getCache().getMaxSize())
            .expireAfterWrite(properties.getCache().getExpireAfterWrite())
            .recordStats()
            .build();
    }

    @Bean
    public IpRequestTracker ipRequestTracker(
            Cache<String, RequestWindow> rateLimitCache,
            RateLimitProperties properties) {
        return new IpRequestTracker(rateLimitCache, properties);
    }

    @Bean
    public WhitelistService whitelistService(RateLimitProperties properties) {
        return new WhitelistService(properties);
    }

    @Bean
    public RateLimitStrategy rateLimitStrategy(
            RateLimitProperties properties,
            IpRequestTracker ipRequestTracker) {

        return switch (properties.getStrategy()) {
            case SLIDING_WINDOW -> new SlidingWindowStrategy(ipRequestTracker, properties);
            case FIXED_WINDOW -> new FixedWindowStrategy(ipRequestTracker, properties);
        };
    }

    @Bean
    public RateLimitMetrics rateLimitMetrics() {
        return new RateLimitMetrics();
    }

    @Bean
    public RateLimiterService rateLimiterService(
            RateLimitStrategy rateLimitStrategy,
            WhitelistService whitelistService,
            RateLimitMetrics rateLimitMetrics,
            RateLimitProperties properties) {

        return new RateLimiterService(
            rateLimitStrategy,
            whitelistService,
            rateLimitMetrics,
            properties
        );
    }
}
```

## Package: com.nanolink.filter

### RateLimitFilter.java
```java
package com.nanolink.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nanolink.dto.ErrorResponse;
import com.nanolink.ratelimit.domain.IpAddress;
import com.nanolink.ratelimit.domain.RateLimitStatus;
import com.nanolink.ratelimit.service.RateLimiterService;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.time.LocalDateTime;

/**
 * Servlet filter for rate limiting HTTP requests based on client IP.
 * Executes before security filters (Order: -100).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class RateLimitFilter implements Filter {

    private static final Logger logger = LoggerFactory.getLogger(RateLimitFilter.class);

    private static final String HEADER_LIMIT = "X-RateLimit-Limit";
    private static final String HEADER_REMAINING = "X-RateLimit-Remaining";
    private static final String HEADER_RESET = "X-RateLimit-Reset";
    private static final String HEADER_RETRY_AFTER = "Retry-After";

    private final RateLimiterService rateLimiterService;
    private final ObjectMapper objectMapper;

    public RateLimitFilter(RateLimiterService rateLimiterService, ObjectMapper objectMapper) {
        this.rateLimiterService = rateLimiterService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String clientIp = IpAddress.extractFrom(httpRequest);

        RateLimitStatus status = rateLimiterService.checkRateLimit(clientIp);

        // Add rate limit headers to all responses
        addRateLimitHeaders(httpResponse, status);

        if (status.isAllowed()) {
            chain.doFilter(request, response);
        } else {
            handleRateLimitExceeded(httpRequest, httpResponse, status);
        }
    }

    private void addRateLimitHeaders(HttpServletResponse response, RateLimitStatus status) {
        response.setHeader(HEADER_LIMIT, String.valueOf(status.getLimit()));
        response.setHeader(HEADER_REMAINING, String.valueOf(status.getRemaining()));
        response.setHeader(HEADER_RESET, String.valueOf(status.getResetTimeEpochSeconds()));
    }

    private void handleRateLimitExceeded(
            HttpServletRequest request,
            HttpServletResponse response,
            RateLimitStatus status) throws IOException {

        String clientIp = IpAddress.extractFrom(request);
        logger.warn("Rate limit exceeded for IP: {} on path: {}", clientIp, request.getRequestURI());

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader(HEADER_RETRY_AFTER, String.valueOf(status.getRetryAfterSeconds()));

        ErrorResponse errorResponse = new ErrorResponse(
            LocalDateTime.now(),
            HttpStatus.TOO_MANY_REQUESTS.value(),
            "Too Many Requests",
            "Rate limit exceeded. Maximum " + status.getLimit() + " requests per second allowed.",
            request.getRequestURI()
        );

        response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
    }
}
```

## Package: com.nanolink.ratelimit.domain

### IpAddress.java
```java
package com.nanolink.ratelimit.domain;

import jakarta.servlet.http.HttpServletRequest;
import java.util.regex.Pattern;

/**
 * Value object representing a validated IP address.
 */
public class IpAddress {

    private static final Pattern IPV4_PATTERN = Pattern.compile(
        "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}" +
        "(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$"
    );

    private final String value;

    private IpAddress(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("IP address cannot be null or blank");
        }
        this.value = value.trim();
    }

    public static IpAddress of(String value) {
        return new IpAddress(value);
    }

    /**
     * Extracts client IP from HTTP request with proxy support.
     * Priority: X-Forwarded-For > X-Real-IP > RemoteAddr
     */
    public static String extractFrom(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }

        String xRealIp = request.getHeader("X-Real-IP");
        if (xRealIp != null && !xRealIp.isBlank()) {
            return xRealIp.trim();
        }

        return request.getRemoteAddr();
    }

    public boolean isValid() {
        return IPV4_PATTERN.matcher(value).matches();
    }

    public String getValue() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        IpAddress ipAddress = (IpAddress) obj;
        return value.equals(ipAddress.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }
}
```

### RequestWindow.java
```java
package com.nanolink.ratelimit.domain;

import java.time.Instant;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe request window for tracking requests within a time period.
 * Uses sliding window algorithm with 1-second granularity.
 */
public class RequestWindow {

    private final ConcurrentLinkedQueue<Instant> requests;
    private final AtomicInteger count;

    public RequestWindow() {
        this.requests = new ConcurrentLinkedQueue<>();
        this.count = new AtomicInteger(0);
    }

    /**
     * Adds a request timestamp to the window.
     */
    public void addRequest(Instant timestamp) {
        requests.offer(timestamp);
        count.incrementAndGet();
    }

    /**
     * Removes requests older than the specified cutoff time.
     * Returns the number of removed requests.
     */
    public int removeOlderThan(Instant cutoff) {
        int removed = 0;
        while (!requests.isEmpty()) {
            Instant oldest = requests.peek();
            if (oldest != null && oldest.isBefore(cutoff)) {
                requests.poll();
                count.decrementAndGet();
                removed++;
            } else {
                break;
            }
        }
        return removed;
    }

    /**
     * Returns the current count of requests in the window.
     */
    public int getCurrentCount() {
        return count.get();
    }

    /**
     * Returns the timestamp of the oldest request, or null if empty.
     */
    public Instant getOldestRequest() {
        return requests.peek();
    }

    /**
     * Returns true if the window is empty.
     */
    public boolean isEmpty() {
        return requests.isEmpty();
    }
}
```

### RateLimitStatus.java
```java
package com.nanolink.ratelimit.domain;

import java.time.Instant;

/**
 * Immutable value object representing the rate limit status for a client.
 */
public class RateLimitStatus {

    private final boolean allowed;
    private final int limit;
    private final int remaining;
    private final Instant resetTime;

    private RateLimitStatus(boolean allowed, int limit, int remaining, Instant resetTime) {
        this.allowed = allowed;
        this.limit = limit;
        this.remaining = Math.max(0, remaining);
        this.resetTime = resetTime;
    }

    public static RateLimitStatus allowed(int limit, int remaining, Instant resetTime) {
        return new RateLimitStatus(true, limit, remaining, resetTime);
    }

    public static RateLimitStatus blocked(int limit, Instant resetTime) {
        return new RateLimitStatus(false, limit, 0, resetTime);
    }

    public boolean isAllowed() {
        return allowed;
    }

    public int getLimit() {
        return limit;
    }

    public int getRemaining() {
        return remaining;
    }

    public Instant getResetTime() {
        return resetTime;
    }

    public long getResetTimeEpochSeconds() {
        return resetTime.getEpochSecond();
    }

    public long getRetryAfterSeconds() {
        return Math.max(1, resetTime.getEpochSecond() - Instant.now().getEpochSecond());
    }

    @Override
    public String toString() {
        return String.format("RateLimitStatus{allowed=%s, limit=%d, remaining=%d, resetTime=%s}",
            allowed, limit, remaining, resetTime);
    }
}
```

## Package: com.nanolink.ratelimit.service

### RateLimiterService.java
```java
package com.nanolink.ratelimit.service;

import com.nanolink.config.RateLimitProperties;
import com.nanolink.metrics.RateLimitMetrics;
import com.nanolink.ratelimit.domain.RateLimitStatus;
import com.nanolink.ratelimit.strategy.RateLimitStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main service for rate limiting orchestration.
 * Coordinates whitelist checking, rate limit enforcement, and metrics.
 */
public class RateLimiterService {

    private static final Logger logger = LoggerFactory.getLogger(RateLimiterService.class);

    private final RateLimitStrategy rateLimitStrategy;
    private final WhitelistService whitelistService;
    private final RateLimitMetrics rateLimitMetrics;
    private final RateLimitProperties properties;

    public RateLimiterService(
            RateLimitStrategy rateLimitStrategy,
            WhitelistService whitelistService,
            RateLimitMetrics rateLimitMetrics,
            RateLimitProperties properties) {

        this.rateLimitStrategy = rateLimitStrategy;
        this.whitelistService = whitelistService;
        this.rateLimitMetrics = rateLimitMetrics;
        this.properties = properties;
    }

    /**
     * Checks if a request from the given IP should be allowed.
     * Whitelisted IPs always bypass rate limiting.
     */
    public RateLimitStatus checkRateLimit(String clientIp) {
        if (whitelistService.isWhitelisted(clientIp)) {
            logger.debug("IP {} is whitelisted, bypassing rate limit", clientIp);
            rateLimitMetrics.incrementWhitelisted();
            return rateLimitStrategy.allowWithoutTracking(clientIp);
        }

        RateLimitStatus status = rateLimitStrategy.checkLimit(clientIp);

        if (status.isAllowed()) {
            rateLimitMetrics.incrementAllowed();
            logger.debug("Request allowed for IP: {} (remaining: {})", clientIp, status.getRemaining());
        } else {
            rateLimitMetrics.incrementBlocked();
            logger.warn("Request blocked for IP: {} (limit: {} req/s)", clientIp, properties.getMaxRequestsPerSecond());
        }

        return status;
    }
}
```

### IpRequestTracker.java
```java
package com.nanolink.ratelimit.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.nanolink.config.RateLimitProperties;
import com.nanolink.ratelimit.domain.RequestWindow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.Instant;

/**
 * Tracks request counts per IP using Caffeine cache.
 * Thread-safe for concurrent access.
 */
public class IpRequestTracker {

    private static final Logger logger = LoggerFactory.getLogger(IpRequestTracker.class);

    private final Cache<String, RequestWindow> cache;
    private final RateLimitProperties properties;

    public IpRequestTracker(Cache<String, RequestWindow> cache, RateLimitProperties properties) {
        this.cache = cache;
        this.properties = properties;
    }

    /**
     * Records a request for the given IP and returns current count.
     */
    public int trackRequest(String clientIp, Instant currentTime) {
        RequestWindow window = cache.get(clientIp, key -> new RequestWindow());

        if (window == null) {
            window = new RequestWindow();
        }

        // Remove expired requests (older than 1 second)
        Instant cutoff = currentTime.minusSeconds(1);
        window.removeOlderThan(cutoff);

        // Add current request
        window.addRequest(currentTime);

        // Update cache
        cache.put(clientIp, window);

        int currentCount = window.getCurrentCount();
        logger.trace("IP: {} - Current count: {} requests in last second", clientIp, currentCount);

        return currentCount;
    }

    /**
     * Gets current request count for IP without tracking a new request.
     */
    public int getCurrentCount(String clientIp, Instant currentTime) {
        RequestWindow window = cache.getIfPresent(clientIp);

        if (window == null) {
            return 0;
        }

        Instant cutoff = currentTime.minusSeconds(1);
        window.removeOlderThan(cutoff);

        return window.getCurrentCount();
    }

    /**
     * Calculates when the rate limit will reset for the given IP.
     */
    public Instant getResetTime(String clientIp) {
        RequestWindow window = cache.getIfPresent(clientIp);

        if (window == null || window.isEmpty()) {
            return Instant.now();
        }

        Instant oldestRequest = window.getOldestRequest();
        return oldestRequest != null ? oldestRequest.plusSeconds(1) : Instant.now();
    }

    /**
     * Returns cache statistics for monitoring.
     */
    public CacheStats getStats() {
        return new CacheStats(
            cache.estimatedSize(),
            cache.stats().hitCount(),
            cache.stats().missCount(),
            cache.stats().evictionCount()
        );
    }

    public record CacheStats(long size, long hits, long misses, long evictions) {}
}
```

### WhitelistService.java
```java
package com.nanolink.ratelimit.service;

import com.nanolink.config.RateLimitProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import jakarta.annotation.PostConstruct;
import java.util.HashSet;
import java.util.Set;

/**
 * Manages IP whitelist for bypassing rate limits.
 * Supports exact IP matching and CIDR notation (future enhancement).
 */
public class WhitelistService {

    private static final Logger logger = LoggerFactory.getLogger(WhitelistService.class);

    private final RateLimitProperties properties;
    private final Set<String> whitelistedIps;

    public WhitelistService(RateLimitProperties properties) {
        this.properties = properties;
        this.whitelistedIps = new HashSet<>();
    }

    @PostConstruct
    public void initialize() {
        whitelistedIps.addAll(properties.getWhitelist());
        logger.info("Initialized whitelist with {} IPs: {}", whitelistedIps.size(), whitelistedIps);
    }

    /**
     * Checks if the given IP is whitelisted.
     */
    public boolean isWhitelisted(String clientIp) {
        boolean whitelisted = whitelistedIps.contains(clientIp);

        if (whitelisted) {
            logger.debug("IP {} found in whitelist", clientIp);
        }

        return whitelisted;
    }

    /**
     * Returns all whitelisted IPs (for monitoring/debugging).
     */
    public Set<String> getWhitelistedIps() {
        return Set.copyOf(whitelistedIps);
    }
}
```

## Package: com.nanolink.ratelimit.strategy

### RateLimitStrategy.java
```java
package com.nanolink.ratelimit.strategy;

import com.nanolink.ratelimit.domain.RateLimitStatus;

/**
 * Strategy interface for rate limiting algorithms.
 * Implementations: SlidingWindowStrategy, FixedWindowStrategy
 */
public interface RateLimitStrategy {

    /**
     * Checks if request should be allowed and tracks it.
     */
    RateLimitStatus checkLimit(String clientIp);

    /**
     * Returns allowed status without tracking (for whitelisted IPs).
     */
    RateLimitStatus allowWithoutTracking(String clientIp);
}
```

### SlidingWindowStrategy.java
```java
package com.nanolink.ratelimit.strategy;

import com.nanolink.config.RateLimitProperties;
import com.nanolink.ratelimit.domain.RateLimitStatus;
import com.nanolink.ratelimit.service.IpRequestTracker;
import java.time.Instant;

/**
 * Sliding window rate limiting strategy.
 * More accurate than fixed window, prevents burst traffic at boundaries.
 */
public class SlidingWindowStrategy implements RateLimitStrategy {

    private final IpRequestTracker ipRequestTracker;
    private final RateLimitProperties properties;

    public SlidingWindowStrategy(IpRequestTracker ipRequestTracker, RateLimitProperties properties) {
        this.ipRequestTracker = ipRequestTracker;
        this.properties = properties;
    }

    @Override
    public RateLimitStatus checkLimit(String clientIp) {
        Instant now = Instant.now();
        int maxRequests = properties.getMaxRequestsPerSecond();

        // Get current count without tracking
        int currentCount = ipRequestTracker.getCurrentCount(clientIp, now);

        if (currentCount >= maxRequests) {
            Instant resetTime = ipRequestTracker.getResetTime(clientIp);
            return RateLimitStatus.blocked(maxRequests, resetTime);
        }

        // Track the request
        int newCount = ipRequestTracker.trackRequest(clientIp, now);
        int remaining = maxRequests - newCount;
        Instant resetTime = now.plusSeconds(1);

        return RateLimitStatus.allowed(maxRequests, remaining, resetTime);
    }

    @Override
    public RateLimitStatus allowWithoutTracking(String clientIp) {
        int maxRequests = properties.getMaxRequestsPerSecond();
        Instant resetTime = Instant.now().plusSeconds(1);
        return RateLimitStatus.allowed(maxRequests, maxRequests, resetTime);
    }
}
```

### FixedWindowStrategy.java
```java
package com.nanolink.ratelimit.strategy;

import com.nanolink.config.RateLimitProperties;
import com.nanolink.ratelimit.domain.RateLimitStatus;
import com.nanolink.ratelimit.service.IpRequestTracker;
import java.time.Instant;

/**
 * Fixed window rate limiting strategy.
 * Simpler implementation but allows burst traffic at window boundaries.
 */
public class FixedWindowStrategy implements RateLimitStrategy {

    private final IpRequestTracker ipRequestTracker;
    private final RateLimitProperties properties;

    public FixedWindowStrategy(IpRequestTracker ipRequestTracker, RateLimitProperties properties) {
        this.ipRequestTracker = ipRequestTracker;
        this.properties = properties;
    }

    @Override
    public RateLimitStatus checkLimit(String clientIp) {
        Instant now = Instant.now();
        int maxRequests = properties.getMaxRequestsPerSecond();

        int currentCount = ipRequestTracker.trackRequest(clientIp, now);

        if (currentCount > maxRequests) {
            Instant resetTime = getNextWindowStart(now);
            return RateLimitStatus.blocked(maxRequests, resetTime);
        }

        int remaining = maxRequests - currentCount;
        Instant resetTime = getNextWindowStart(now);

        return RateLimitStatus.allowed(maxRequests, remaining, resetTime);
    }

    @Override
    public RateLimitStatus allowWithoutTracking(String clientIp) {
        int maxRequests = properties.getMaxRequestsPerSecond();
        Instant resetTime = getNextWindowStart(Instant.now());
        return RateLimitStatus.allowed(maxRequests, maxRequests, resetTime);
    }

    private Instant getNextWindowStart(Instant now) {
        long currentSecond = now.getEpochSecond();
        return Instant.ofEpochSecond(currentSecond + 1);
    }
}
```

## Package: com.nanolink.metrics

### RateLimitMetrics.java
```java
package com.nanolink.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * Micrometer metrics collector for rate limiting.
 * Exposed via /actuator/metrics
 */
@Component
public class RateLimitMetrics {

    private final Counter allowedCounter;
    private final Counter blockedCounter;
    private final Counter whitelistedCounter;

    public RateLimitMetrics(MeterRegistry meterRegistry) {
        this.allowedCounter = Counter.builder("ratelimit.requests.allowed")
            .description("Number of requests allowed by rate limiter")
            .register(meterRegistry);

        this.blockedCounter = Counter.builder("ratelimit.requests.blocked")
            .description("Number of requests blocked by rate limiter")
            .register(meterRegistry);

        this.whitelistedCounter = Counter.builder("ratelimit.requests.whitelisted")
            .description("Number of requests from whitelisted IPs")
            .register(meterRegistry);
    }

    public void incrementAllowed() {
        allowedCounter.increment();
    }

    public void incrementBlocked() {
        blockedCounter.increment();
    }

    public void incrementWhitelisted() {
        whitelistedCounter.increment();
    }

    public double getAllowedCount() {
        return allowedCounter.count();
    }

    public double getBlockedCount() {
        return blockedCounter.count();
    }

    public double getWhitelistedCount() {
        return whitelistedCounter.count();
    }
}
```

## Dependencies to Add (pom.xml)

```xml
<!-- Caffeine Cache -->
<dependency>
    <groupId>com.github.ben-manes.caffeine</groupId>
    <artifactId>caffeine</artifactId>
    <version>3.1.8</version>
</dependency>

<!-- Micrometer (already included via Actuator, but ensure it's present) -->
<dependency>
    <groupId>io.micrometer</groupId>
    <artifactId>micrometer-core</artifactId>
</dependency>
```

## Configuration Example (application.yml)

```yaml
nanolink:
  rate-limit:
    enabled: true
    max-requests-per-second: 5
    strategy: SLIDING_WINDOW  # or FIXED_WINDOW
    whitelist:
      - 127.0.0.1              # Localhost
      - "::1"                  # IPv6 localhost
      - 10.0.0.0/8             # Internal network (future: CIDR support)
    cache:
      max-size: 10000
      expire-after-write: 5s

management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
  metrics:
    enable:
      ratelimit: true
```

---

> *Generated by Claude Code - @Architect*
