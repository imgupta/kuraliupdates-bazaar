# Hosting and deployment architecture

## Current topology

The repository contains one web application codebase and one Spring Boot backend service.

- **Vercel:** serves the React/Vite web app builds. `vercel.json` rewrites `/api/v1/:path*` to `https://kuraliupdates-bazaar.onrender.com/api/v1/:path*`, then falls back to `/index.html` for client-side routes.
- **Render:** runs the Dockerized Spring Boot backend from `backend-java-spring/`, branch `main`. The backend listens on `0.0.0.0:$PORT` and uses context path `/api/v1`.
- **Oracle Autonomous Database:** persistent application store, connected from Render using walletless JDBC Thin TCPS with OCI TLS authentication. Hibernate DDL is disabled; Flyway owns schema evolution.
- **Environment:** owner-designated hosted environment is shared staging. Do not call it production or infer environment isolation from custom domains/provider labels.

```mermaid
flowchart LR
  B[Browser] --> V[Vercel static web app]
  V -->|/api/v1/* rewrite| R[Render Spring Boot Docker service]
  R -->|JDBC Thin TCPS| O[(Oracle Autonomous DB)]
  R -->|Flyway at startup| O
  R --> RS[Resend email API]
  R --> M[MSG91 SMS API]
  R --> G[Google Cloud Vision API - optional]
  R --> C[ClamAV clamd - required for scanned uploads]
```

## Vercel configuration

- Keep browser API calls relative to `/api/v1`; do not expose backend secrets or provider keys in Vercel variables.
- SPA fallback routes unknown frontend paths to `/index.html`.
- Edge headers include HSTS, nosniff, frame denial, referrer and permissions policies. CSP is configured as report-only in the current repository.
- Role-specific builds may exist as separate Vercel projects, but they share the same repository/runtime and backend contract. A portal-specific deployment does not imply a separate backend or database.

## Render configuration

Runtime configuration is supplied through Render environment variables/secrets. Important keys:

| Variable | Purpose |
|---|---|
| `PORT` | Render-assigned HTTP port |
| `ORACLE_JDBC_URL` | OCI TLS-authentication JDBC Thin URL |
| `ORACLE_USERNAME`, `ORACLE_PASSWORD` | Oracle credentials |
| `JWT_SECRET` | Application session/token signing secret |
| `RESEND_API_KEY`, `OTP_EMAIL_FROM` | Email OTP provider |
| `MSG91_AUTH_KEY`, `MSG91_TEMPLATE_ID`, `MSG91_COUNTRY_CODE` | SMS OTP provider |
| `APP_SELLER_INVOICE_VISION_API_KEY` (or legacy `SELLER_INVOICE_VISION_API_KEY`) | Optional Vision OCR |
| `CLAMAV_HOST`, `CLAMAV_PORT`, `CLAMAV_TIMEOUT_MS` | Malware scanning service |
| `KU_SECURITY_TRUSTED_PROXY_CIDRS` | Must remain empty until actual proxy CIDRs are verified |

Never put secrets in source, Docker build arguments, frontend variables, logs or documentation.

## Health and startup

- `GET /api/v1/health/live` reports process liveness only.
- `GET /api/v1/health/ready` and `GET /api/v1/health` report Flyway/database readiness and return 503 when not ready.
- The backend binds its HTTP listener independently of transient Oracle availability; business readiness remains false until migration and datasource checks succeed.
- Compare the deployed backend commit and startup logs separately from Vercel frontend deployment status.

## Release procedure

1. Review the PR diff and required CI checks.
2. Verify Vercel build/deployment state for each affected frontend project and the exact source SHA.
3. Verify Render image build, rollout LIVE state and deployed backend SHA.
4. Verify health/readiness and sanitized Flyway startup outcome.
5. Run read-only smoke checks.
6. Run mutating E2E only against an explicitly verified staging Oracle target with synthetic fixtures and run-scoped cleanup.

A build is not a deployment; a deployment is not readiness; readiness is not proof that every business journey works. Do not run schema resets or destructive cleanup against an unverified database. Applied Flyway migrations are immutable; use forward migrations for schema corrections.
