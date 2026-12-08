# Backend runtime and deployment

## Render service

- Service: `kuraliupdates-bazaar`
- Branch: `main`
- Root directory: `backend-java-spring/`
- Runtime: Docker
- Current public API base: `https://kuraliupdates-bazaar.onrender.com/api/v1`
- Planned custom API base (only after Render domain and TLS verification): `https://api.kuraliupdates.com/api/v1`
- Application context path: `/api/v1`
- Listener: `0.0.0.0:$PORT` (Render currently detects port 10000; local default is 8080)

## Oracle connectivity

The current runtime configuration uses walletless Oracle JDBC Thin TCPS with OCI TLS authentication. Render secrets provide:

- `ORACLE_JDBC_URL`: TLS-authentication JDBC Thin connection descriptor from OCI.
- `ORACLE_USERNAME`
- `ORACLE_PASSWORD`

Do not configure Oracle wallet directories, TNS aliases, wallet files or OraclePKI dependencies for this runtime path. Keep credentials in Render secret settings only.

Hibernate DDL generation is disabled. Flyway owns schema evolution. Source migration presence is not proof that a migration has been applied to the connected database; verify sanitized Render startup logs and, when authorized, the target database's Flyway history.

## Startup and health

- `GET /api/v1/health/live`: process liveness only; configure this as Render's HTTP Health Check Path.
- `GET /api/v1/health/ready`: Flyway and Oracle readiness.
- `GET /api/v1/health`: readiness alias.
- Business routes remain unavailable until migrations and datasource checks complete.

In Render Dashboard → service → Settings → Health Checks, set the Health Check Path to `/api/v1/health/live`. Do not use the readiness endpoint as the platform liveness check: an Oracle or migration delay must not cause Render to treat a healthy HTTP process as dead.

The application may bind its HTTP listener while Oracle is temporarily unavailable; that does not make business routes ready. Keep liveness and readiness distinct.

## Direct API hostname migration

The frontend shared API configuration accepts `VITE_API_BASE_URL`. It defaults to same-origin `/api/v1`, preserving the existing Vercel rewrite.

To move API traffic off the Vercel external rewrite:

1. Add `api.kuraliupdates.com` to this Render web service's Custom Domains.
2. Create the DNS CNAME using the exact target shown by Render; remove conflicting AAAA records if present.
3. Verify the custom domain in Render and wait for its TLS certificate to become active.
4. Check `https://api.kuraliupdates.com/api/v1/health/live` returns HTTP 200.
5. Set `VITE_API_BASE_URL=https://api.kuraliupdates.com/api/v1` in each of the six Vercel projects and redeploy them.
6. Verify CORS for all six portal origins, OTP, and read-only E2E flows.
7. Retain the existing Vercel rewrite as rollback until all portal checks pass.

Do not set the Vercel variable or remove the rewrite before the custom domain is verified. The Render connector used for this workflow does not expose a service-settings/custom-domain update action, so the dashboard steps above require an owner action.

## Provider integrations

Provider keys are supplied through Render environment/secrets:

- Email OTP: `RESEND_API_KEY`, `OTP_EMAIL_FROM`.
- SMS OTP: `MSG91_AUTH_KEY`, `MSG91_TEMPLATE_ID`, optional `MSG91_COUNTRY_CODE`.
- Optional seller invoice OCR: `APP_SELLER_INVOICE_VISION_API_KEY` (legacy alias `SELLER_INVOICE_VISION_API_KEY`).
- Malware scanning: `CLAMAV_HOST`, `CLAMAV_PORT`, `CLAMAV_TIMEOUT_MS`.

Do not expose provider keys to Vercel/browser variables. OCR is optional; ClamAV scanning fails closed when unavailable.

## Release verification

After a backend or API-routing change:
1. Verify Render image build and rollout reaches LIVE.
2. Compare deployed backend SHA with the intended backend source SHA.
3. Check direct liveness and readiness endpoints.
4. Confirm a test request appears in Render request logs.
5. Verify the Vercel rewrite fallback before migrating; then test direct API-origin requests from all six portals.
6. Inspect sanitized startup logs for Oracle connectivity and Flyway outcome.
7. Verify external provider configuration separately when testing the related flow.

A Docker build or Render LIVE state alone does not prove Oracle readiness or end-to-end behavior. The owner-designated hosted environment is shared staging; verify the target database before write-heavy tests.
