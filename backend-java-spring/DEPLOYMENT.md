# Backend runtime and deployment

## Render service

- Service: `kuraliupdates-bazaar`
- Branch: `main`
- Root directory: `backend-java-spring/`
- Runtime: Docker
- Public API base: `https://kuraliupdates-bazaar.onrender.com/api/v1`
- Application context path: `/api/v1`
- Listener: `0.0.0.0:$PORT` (default 8080 for local execution)

## Oracle connectivity

The current runtime configuration uses walletless Oracle JDBC Thin TCPS with OCI TLS authentication. Render secrets provide:

- `ORACLE_JDBC_URL`: TLS-authentication JDBC connection descriptor from OCI.
- `ORACLE_USERNAME`
- `ORACLE_PASSWORD`

Do not configure Oracle wallet directories, TNS aliases, wallet files or OraclePKI dependencies for this runtime path. Keep credentials in Render secret settings only.

Hibernate DDL generation is disabled. Flyway owns schema evolution. Source migration presence is not proof that a migration has been applied to the connected database; verify sanitized Render startup logs and, when authorized, the target database's Flyway history.

## Startup and health

- `GET /api/v1/health/live`: process liveness only.
- `GET /api/v1/health/ready`: Flyway and Oracle readiness.
- `GET /api/v1/health`: readiness alias.
- Business routes remain unavailable until migrations and datasource checks complete.

The application may bind its HTTP listener while Oracle is temporarily unavailable; that does not make business routes ready. Keep liveness and readiness distinct.

## Provider integrations

Provider keys are supplied through Render environment/secrets:

- Email OTP: `RESEND_API_KEY`, `OTP_EMAIL_FROM`.
- SMS OTP: `MSG91_AUTH_KEY`, `MSG91_TEMPLATE_ID`, optional `MSG91_COUNTRY_CODE`.
- Optional seller invoice OCR: `APP_SELLER_INVOICE_VISION_API_KEY` (legacy alias `SELLER_INVOICE_VISION_API_KEY`).
- Malware scanning: `CLAMAV_HOST`, `CLAMAV_PORT`, `CLAMAV_TIMEOUT_MS`.

Do not expose provider keys to Vercel/browser variables. OCR is optional; ClamAV scanning fails closed when unavailable.

## Release verification

After a backend change:
1. Verify Render image build and rollout reaches LIVE.
2. Compare deployed backend SHA with the intended backend source SHA.
3. Check liveness and readiness endpoints.
4. Inspect sanitized startup logs for Oracle connectivity and Flyway outcome.
5. Verify external provider configuration separately when testing the related flow.

A Docker build or Render LIVE state alone does not prove Oracle readiness or end-to-end behavior. The owner-designated hosted environment is shared staging; verify the target database before write-heavy tests.
