# ADR-008: Rate Limiting Architecture for IP-Based Request Throttling

**Status:** Proposed
**Date:** 2026-01-21
**Deciders:** @Architect, @DevOps, @Dev, @Product

## Context

NanoLink MVP requires IP-based rate limiting to prevent abuse and ensure service availability. The system must handle high-throughput scenarios while maintaining low latency for legitimate users.

### Requirements
- **US-001 (#24):** Detect and block IPs exceeding 5 requests/second
- **US-002 (#25):** Support whitelist for trusted IPs (monitoring, health checks, partner integrations)
- **US-003 (#26):** Externalize configuration via `application.yml`
- **US-004 (#27):** Expose metrics via Spring Actuator and Micrometer
- **US-005 (#28):** Return standard HTTP rate limit headers (X-RateLimit-*)

### Constraints
- Java 21 + Spring Boot 3.2.1
- No Lombok (explicit code for AI agent compatibility)
- In-memory solution preferred for MVP (no Redis dependency)
- Must integrate seamlessly with existing controller layer
- Latency overhead < 5ms per request

## Decision

We will implement an **IP-based rate limiting system** using:

1. **Caffeine Cache** for in-memory request tracking
2. **Sliding Window Strategy** as default algorithm
3. **Servlet Filter** for request interception
4. **Strategy Pattern** for extensible rate limiting algorithms
5. **Spring Actuator + Micrometer** for observability

### Architecture Components

#### 1. RateLimitFilter (Servlet Filter)
- **Order:** `-100` (executes before security filters)
- **Responsibility:**
  - Extract client IP from request
  - Delegate rate limit check to `RateLimiterService`
  - Add HTTP headers (X-RateLimit-Limit, X-RateLimit-Remaining, X-RateLimit-Reset)
  - Return 429 Too Many Requests when limit exceeded
  - Include `Retry-After` header with seconds until reset

#### 2. RateLimiterService (Orchestrator)
- **Responsibility:**
  - Check if IP is whitelisted (bypass rate limiting)
  - Coordinate between `IpRequestTracker` and `WhitelistService`
  - Apply configured `RateLimitStrategy`
  - Emit metrics for monitoring

#### 3. IpRequestTracker (Request Counter)
- **Responsibility:**
  - Track request counts per IP using Caffeine Cache
  - Maintain sliding time windows (1-second buckets)
  - Auto-evict expired entries (TTL: 5 seconds)
  - Thread-safe increment operations

#### 4. WhitelistService (IP Whitelist Management)
- **Responsibility:**
  - Load whitelisted IPs from `application.yml`
  - Support CIDR notation (e.g., `10.0.0.0/8`)
  - Validate IP addresses at startup
  - Provide O(1) lookup for whitelisted IPs

#### 5. RateLimitStrategy (Algorithm Interface)
- **Implementations:**
  - **SlidingWindowStrategy (Default):** More accurate, distributes load evenly
  - **FixedWindowStrategy (Alternative):** Simpler, but prone to burst traffic at window boundaries

#### 6. RateLimitMetrics (Observability)
- **Metrics:**
  - `ratelimit.requests.allowed` (Counter)
  - `ratelimit.requests.blocked` (Counter)
  - `ratelimit.requests.whitelisted` (Counter)
  - `ratelimit.current.load` (Gauge) - Current requests/sec per IP
- **Exposed via:** `/actuator/metrics`

### Configuration Schema

```yaml
# application.yml
nanolink:
  rate-limit:
    enabled: true
    max-requests-per-second: 5
    strategy: SLIDING_WINDOW  # or FIXED_WINDOW
    whitelist:
      - 127.0.0.1              # Localhost
      - 10.0.0.0/8             # Internal network
      - 192.168.1.100          # Partner API
    cache:
      max-size: 10000          # Max IPs to track
      expire-after-write: 5s   # Eviction TTL
```

### HTTP Response Headers

**Successful Request (200 OK):**
```http
X-RateLimit-Limit: 5
X-RateLimit-Remaining: 3
X-RateLimit-Reset: 1706785200
```

**Rate Limited Request (429 Too Many Requests):**
```http
HTTP/1.1 429 Too Many Requests
X-RateLimit-Limit: 5
X-RateLimit-Remaining: 0
X-RateLimit-Reset: 1706785200
Retry-After: 1
Content-Type: application/json

{
  "timestamp": "2026-01-21T14:30:00",
  "status": 429,
  "error": "Too Many Requests",
  "message": "Rate limit exceeded. Max 5 requests per second.",
  "path": "/api/shorten"
}
```

## Consequences

### Positive
- **Low Latency:** Caffeine is optimized for high-performance caching (< 1ms overhead)
- **No External Dependencies:** In-memory solution eliminates Redis operational complexity
- **Transparent Integration:** Servlet Filter approach requires no controller modifications
- **Extensible:** Strategy pattern allows easy algorithm swapping (fixed → sliding → token bucket)
- **Observable:** Metrics exposed via existing Actuator endpoints
- **Standard Compliance:** X-RateLimit-* headers follow IETF draft standards
- **Testable:** All components are unit-testable with clear boundaries

### Negative
- **Memory Footprint:** Caffeine cache grows with unique IP count (mitigated by max-size + TTL)
- **No Distributed State:** Rate limits are per-instance (not shared across multiple pods)
  - **Mitigation:** Acceptable for MVP; future ADR will address Redis-based distributed rate limiting
- **IP Spoofing Risk:** Client IP can be spoofed if behind untrusted proxies
  - **Mitigation:** Use `X-Forwarded-For` header validation (configure trusted proxy list)
- **Whitelist Management:** Static configuration requires application restart
  - **Mitigation:** Future enhancement can add dynamic whitelist via admin API

### Trade-offs
| Aspect | Caffeine (Chosen) | Redis (Alternative) |
|--------|-------------------|---------------------|
| Latency | < 1ms | 5-10ms (network + serialization) |
| Complexity | Low | Medium (infrastructure + client config) |
| Distributed | No | Yes |
| Persistence | No | Yes (optional) |
| Operational Cost | None | Infrastructure + monitoring |

## Alternatives Considered

### 1. Redis-Based Distributed Rate Limiting
**Rejected for MVP because:**
- Adds operational complexity (Redis deployment, monitoring, failover)
- Introduces network latency (5-10ms per check)
- Overkill for single-instance MVP deployment
- Can be added later via ADR-009 when horizontal scaling is required

**When to reconsider:**
- Multiple application instances deployed
- Rate limits must be enforced globally across all instances
- Persistence of rate limit state is required

### 2. Spring Cloud Gateway Rate Limiter
**Rejected because:**
- Requires migrating to Spring Cloud Gateway (not using API Gateway in MVP)
- Introduces heavyweight framework dependency
- Not applicable for embedded servlet container architecture

### 3. Token Bucket Algorithm
**Deferred for future consideration:**
- More complex implementation
- Allows burst traffic (may not align with strict 5 req/s requirement)
- Can be added as alternative strategy if business requirements change

### 4. Annotation-Based Rate Limiting (@RateLimited)
**Rejected because:**
- Requires AOP configuration and method-level interceptors
- Less flexible for different endpoints (e.g., /api/shorten vs /{code})
- Filter-based approach provides centralized control

## Implementation Notes

### Phase 1: Core Rate Limiting (Sprint 1)
1. Create `RateLimitProperties` configuration class
2. Implement `IpRequestTracker` with Caffeine cache
3. Implement `SlidingWindowStrategy`
4. Create `RateLimitFilter` and register with Spring Boot
5. Add unit tests for all components

### Phase 2: Whitelist & Observability (Sprint 1)
1. Implement `WhitelistService` with CIDR support
2. Add `RateLimitMetrics` with Micrometer
3. Configure Actuator endpoints
4. Add integration tests

### Phase 3: Documentation & Operations (Sprint 1)
1. Update API documentation with rate limit headers
2. Add Grafana dashboard JSON for metrics visualization
3. Document operational procedures (whitelist management)

### Caffeine Cache Configuration

```java
@Configuration
public class RateLimitConfiguration {

    @Bean
    public Cache<String, RequestWindow> rateLimitCache(RateLimitProperties properties) {
        return Caffeine.newBuilder()
            .maximumSize(properties.getCache().getMaxSize())
            .expireAfterWrite(properties.getCache().getExpireAfterWrite())
            .recordStats() // Enable statistics for metrics
            .build();
    }
}
```

### IP Extraction Strategy

```java
/**
 * Extracts client IP with proxy support.
 * Priority:
 * 1. X-Forwarded-For (if from trusted proxy)
 * 2. X-Real-IP
 * 3. RemoteAddr
 */
public String extractClientIp(HttpServletRequest request) {
    String xForwardedFor = request.getHeader("X-Forwarded-For");
    if (xForwardedFor != null && isTrustedProxy(request.getRemoteAddr())) {
        return xForwardedFor.split(",")[0].trim();
    }

    String xRealIp = request.getHeader("X-Real-IP");
    if (xRealIp != null) {
        return xRealIp;
    }

    return request.getRemoteAddr();
}
```

### Sliding Window Algorithm (Pseudocode)

```
FUNCTION isAllowed(ip, currentTime):
    window = cache.get(ip)

    IF window is null:
        window = new RequestWindow(currentTime)
        cache.put(ip, window)
        RETURN true

    // Remove requests older than 1 second
    window.removeOlderThan(currentTime - 1_second)

    IF window.size() < MAX_REQUESTS_PER_SECOND:
        window.addRequest(currentTime)
        cache.put(ip, window)
        RETURN true
    ELSE:
        RETURN false
```

### Metrics Dashboard Example

```
Rate Limiting Metrics
---------------------
Total Requests:       15,234
Allowed Requests:     14,890 (97.7%)
Blocked Requests:        344 (2.3%)
Whitelisted Requests:    120

Top Blocked IPs:
1. 203.0.113.45 - 89 blocks
2. 198.51.100.23 - 67 blocks
3. 192.0.2.100 - 45 blocks
```

## Security Considerations

1. **DDoS Protection:** Rate limiting provides first line of defense against volumetric attacks
2. **IP Spoofing:** Validate X-Forwarded-For only from trusted proxies (configure in properties)
3. **Cache Poisoning:** Use validated IP addresses as cache keys (sanitize input)
4. **Resource Exhaustion:** Caffeine max-size prevents unbounded memory growth

## Testing Strategy

### Unit Tests
- `IpRequestTrackerTest`: Verify request counting and expiration
- `SlidingWindowStrategyTest`: Validate algorithm correctness
- `WhitelistServiceTest`: Test IP matching and CIDR notation
- `RateLimitFilterTest`: Mock filter chain behavior

### Integration Tests
- `RateLimitIntegrationTest`: End-to-end filter execution with TestRestTemplate
- Verify 429 responses after exceeding limit
- Verify whitelisted IPs bypass rate limiting
- Verify correct HTTP headers in all scenarios

### Load Tests
- Use Apache JMeter or Gatling
- Simulate 1000 concurrent users
- Verify rate limiting enforcement under load
- Measure filter latency (target: < 5ms p99)

## Migration Path to Distributed Rate Limiting

When horizontal scaling is required (future ADR-009):

1. Create `RedisRateLimitStrategy` implementing same interface
2. Use Spring Data Redis with Lua scripts for atomic operations
3. Configure via `nanolink.rate-limit.storage: redis`
4. No controller code changes required (transparent swap)

Example Redis Lua script:
```lua
local key = KEYS[1]
local limit = tonumber(ARGV[1])
local ttl = tonumber(ARGV[2])
local current = redis.call('INCR', key)
if current == 1 then
    redis.call('EXPIRE', key, ttl)
end
return {current, limit}
```

## References

- [IETF Draft: RateLimit Header Fields](https://datatracker.ietf.org/doc/html/draft-ietf-httpapi-ratelimit-headers)
- [Caffeine Cache Documentation](https://github.com/ben-manes/caffeine/wiki)
- [Spring Boot Filter Registration](https://docs.spring.io/spring-boot/docs/current/reference/html/web.html#web.servlet.embedded-container.servlets-filters-listeners)
- [Micrometer Metrics](https://micrometer.io/docs)

## Review Checklist

- [ ] Architecture reviewed by @DevOps (operational feasibility)
- [ ] Performance benchmarks conducted (< 5ms latency)
- [ ] Security review completed (IP spoofing mitigations)
- [ ] Integration with existing Actuator endpoints verified
- [ ] Documentation updated (API docs, operations runbook)
- [ ] Migration path to distributed rate limiting documented

---

> *Generated by Claude Code - @Architect*
