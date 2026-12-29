[![CI](https://github.com/andleena-dev/gateway-limiter/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/andleena-dev/gateway-limiter/actions/workflows/ci.yml)

# Gateway Limiter

A resilient, Redis-backed per-user rate limiter built with Spring Boot.

## Features
- Per-user rate limiting enforced via servlet filter (`RateLimitFilter.java`)
- Externalized configuration (`limit-per-minute`, `window-ttl-seconds`, `retry-after-cap-seconds`)
- Standardized `429 Too Many Requests` JSON responses with `Retry-After` guidance
- Local Redis orchestration via Docker Compose

## Architecture & Flow
1. Incoming request enters `RateLimitFilter` and resolves the user identifier.
2. Redis tracks request counts for the active window using the configured TTL.
3. Requests within `rate-limit.limit-per-minute` proceed to controllers (`HealthController`, `RateLimitController`).
4. Requests exceeding the limit are rejected with HTTP `429` and JSON error payload.

## Configuration (`src/main/resources/application.yml`)
```yaml
rate-limit:
  limit-per-minute: 5
  window-ttl-seconds: 70
  retry-after-cap-seconds: 60
  ```
## Rate Limiter & CI
- **Endpoint:** `GET /api/data` with `X-User-Id` header (Redis-backed limit: 5 requests/minute, returns `429` on excess).
- **Local run:** `docker compose up -d --build` (stop & clean: `docker compose down -v`).
- **CI:** GitHub Actions (`.github/workflows/ci.yml`) runs Maven tests & packaging (`mvn -B test package`) and Docker image build on `main`.
## Demo / Screenshots

### 1. Allowed Request (`200 OK`)
![200 OK Response](screenshots/ok-response.png)

### 2. Rate Limit Exceeded (`429 Too Many Requests`)
![429 Too Many Requests](screenshots/rate-limit-429.png)
