# Gateway Limiter

A resilient, Redis-backed per-user rate limiter built with Spring Boot.

## Features
- **Fixed-Window Rate Limiting**: Uses `OncePerRequestFilter` and Redis atomic increments (`rl:<userId>:<window>`).
- **Fail-Open Resiliency**: If Redis is unavailable, requests fail open (HTTP `200`) instead of crashing the API.
- **Standardized Headers & JSON Errors**: Sets `X-RateLimit-Limit`, `X-RateLimit-Remaining`, and `Retry-After` headers, and returns a structured JSON payload on HTTP `429`.
- **Externalized Config**: Limits, TTL, and retry-after caps are configurable via `application.yml`.

## Configuration (`src/main/resources/application.yml`)
```yaml
rate-limit:
  limit-per-minute: 5
  window-ttl-seconds: 70
  retry-after-cap-seconds: 60