# Hosting and deployment architecture

## Current topology

The repository contains one web application codebase and one Spring Boot backend service.

- **Vercel:** serves the React/Vite web app builds. By default, browser requests use same-origin `/api/v1`; `vercel.json` rewrites them to `https://kuraliupdates-bazaar.onrender.com/api/v1/:path*`, then falls back to `/index.html` for client-side routes.
- **Render:** runs the Dockerized Spring Boot backend from `backend-java-spring/`, branch `main`. The backend listens on `0.0.0.0:$PORT` and uses context path `/api/v1`.
- **Oracle Autonomous Database:** persistent application store, connected from Render using walletless JDBC Thin TCPS with OCI TLS authentication. Hibernate DDL is disabled; Flyway owns schema evolution.
- **Environment:** owner-designated hosted environment is shared staging. Do not call it production or infer environment isolation from custom domains/provider labels.

```mermaid
flowchart LR
  B[Browser] --> V[Vercel static web app]
  V -->|default same-origin /api/v1 rewrite| R[Render Spring Boot Docker service]
  B -.->|optional direct API origin after DNS and TLS verification| R
  R -->|JDBC Thin TCPS| O[(Oracle Autonomous DB)]
  R -->|Flyway at startup| O
  R --> RS[Resend email API]
  R --> M[MSG91 SMS API]
  R --> G[Google Cloud Vision API - optional]
  R --> C[ClamAV clamd - required for scanned uploads]
```

## Vercel configuration

- The shared browser API base is configurable with `VITE_API_BASE_URL`.
- Leave `VITE_API_BASE_URL` unset to preserve the current same-origin `/api/v1` behavior and Vercel rewrite.
- Only after the Render custom domain `api.kuraliupdates.com` has been added, DNS-verified and issued a valid TLS certificate, set `VITE_API_BASE_URL=https://api.kuraliupdates.com/api/v1` in each of the six Vercel portal projects (Bazaar, Buyer, Seller, Delivery, Admin and Daily Help), for the intended deployment environment, then redeploy those projects.
- Do not switch the Vercel projects to the direct API origin before Render domain verification. The direct-origin option is a controlled migration path, not an assumption that the hostname is already configured.
- Do not expose backend secrets or provider keys in Vercel variables.
- SPA fallback routes unknown frontend paths to `/index.html`.
- Edge headers include HSTS, nosniff, frame denial, referrer and permissions policies. CSP is configured as report-only in the current repository.
- Role-specific builds may exist as separate Vercel projects, but they share the same repository/runtime and backend contract. A portal-specific deployment does not imply a separate backend or database.

## Render configuration

Runtime configuration is supplied through Render environment variables/secrets. Important keys:

| Variable | Purpose |
|---|---|
| `PORT` | Render-assigned HTTP port (currently detected as 10000) |
| `ORACLE_JDBC_URL` | OCI TLS-authentication JDBC Thin URL |
| `ORACLE_USERNAME`, `ORACLE_PASSWORD` | Oracle credentials |
| `JWT_SECRET` | Application session/token signing secret |
| `RESEND_API_KEY`, `OTP_EMAIL_FROM` | Email OTP provider |
| `MSG91_AUTH_KEY`, `MSG91_TEMPLATE_ID`, `MSG91_COUNTRY_CODE` | SMS OTP provider |
| `APP_SELLER_INVOICE_VISION_API_KEY` (or legacy `SELLER_INVOICE_VISION_API_KEY`) | Optional Vision OCR |
| `CLAMAV_HOST`, `CLAMAV_PORT`, `CLAMAV_TIMEOUT_MS` | Malware scanning service |
| `KU_SECURITY_TRUSTED_PROXY_CIDRS` | Must remain empty until actual proxy CIDRs are verified |

Never put secrets in source, Docker build arguments, frontend variables, logs or documentation.

### Render Dashboard settings to apply

- Set **Settings → Health Checks → Health Check Path** to `/api/v1/health/live`.
- Use the liveness endpoint, not `/api/v1/health/ready`: liveness does not depend on Oracle, while readiness intentionally returns 503 until Flyway and the database are ready.
- Keep the public listener bound to `0.0.0.0:$PORT`; Render currently detects port `10000`. Do not hard-code a second public port.
- Add `api.kuraliupdates.com` under **Settings → Custom Domains** on the Render web service. Follow Render's exact DNS target, verify the domain and wait for TLS issuance before switching any Vercel project to the direct API origin.

## Health and startup

- `GET /api/v1/health/live` reports process liveness only and is safe for Render's HTTP health check.
- `GET /api/v1/health/ready` and `GET /api/v1/health` report Flyway/database readiness and return 503 when not ready.
- The backend binds its HTTP listener independently of transient Oracle availability; business readiness remains false until migration and datasource checks succeed.
- Compare the deployed backend commit and startup logs separately from Vercel frontend deployment status.

## Release procedure

1. Review the PR diff and required CI checks.
2. Apply and verify the Render health-check setting and API custom-domain/TLS setup.
3. Verify Vercel build/deployment state for each affected frontend project and the exact source SHA.
4. Verify Render image build, rollout LIVE state and deployed backend SHA.
5. Verify direct API liveness/readiness and request arrival in Render logs.
6. Verify the Vercel rewrite fallback before migrating; then verify the direct API origin from each portal.
7. Run read-only smoke checks.
8. Run mutating E2E only against an explicitly verified staging Oracle target with synthetic fixtures and run-scoped cleanup.

A build is not a deployment; a deployment is not readiness; readiness is not proof that every business journey works. Do not run schema resets or destructive cleanup against an unverified database. Applied Flyway migrations are immutable; use forward migrations for schema corrections.
