# KuraliUpdates end-to-end testing

## Test layers

- Frontend: type checks, unit/regression tests and role-specific Vite builds.
- Backend: Maven unit/integration tests.
- Browser: Playwright role/login and portal journeys.
- Staging API: guarded, read-only health and smoke checks.
- Mutating lifecycle tests: trusted/manual/scheduled workflows only, with verified staging target, synthetic fixtures and run-scoped cleanup.

## Main workflow and source

- Workflow: [`.github/workflows/e2e-login.yml`](.github/workflows/e2e-login.yml)
- Playwright config: [`playwright.config.ts`](playwright.config.ts)
- Browser tests: [`e2e/login.spec.ts`](e2e/login.spec.ts)
- Staging config template: [`.github/e2e-staging-config.example.json`](.github/e2e-staging-config.example.json)
- Current test and release safety: [Testing and release](docs/TESTING-AND-RELEASE.md)

## Local execution

```bash
bun install --frozen-lockfile
bunx playwright install chromium
E2E_BASE_URL=https://bazaar.kuraliupdates.com bunx playwright test
```

Frontend regression examples:

```bash
bun run lint
node --import tsx --test tests/routeConfig.test.ts
node --import tsx --test tests/roleRouteAccess.test.ts
node --import tsx --test tests/portalRedirect.test.ts
bun run build
bun run build:portals
```

Backend:

```bash
cd backend-java-spring
mvn clean verify
```

## Authenticated staging tests

Authenticated staging workflows require four GitHub Actions repository secrets.

- `E2E_STAGING_CONFIG_JSON` holds the staging target settings, allowlisted fixture identities, opt-ins and separate OTP capture configuration.
- `E2E_STAGING_TEST_IDENTITY` is the founder-confirmed, existing allowlisted staging email. The workflows use this one identity for all five roles and the buyer email, without logging it. If it differs from the identities in the original JSON, all transactional and OTP opt-ins are disabled until the synthetic fixture configuration is explicitly aligned and verified. Fixture phone and profile IDs are sourced from the separate fixture secret and must pass preflight.
- `E2E_STAGING_FIXTURE_JSON` holds only the synthetic non-dialable buyer phone and the three dedicated `E2E-FIXTURE-*` role profile IDs. Its values are verified by the read-only five-role preflight. If the new fixture differs from the original JSON, OTP and transactional opt-ins are disabled (including manual transaction parameters) until independently verified and explicitly aligned. No production data or real delivery/contact values are permitted.
- `E2E_FLOW_AUTH_TOKEN` must match the staging Render variable of the same name exactly. Generate 32 random bytes and encode as hex. Workflows reject missing values, template placeholders, fewer than 32 printable non-space ASCII characters or fewer than eight distinct characters. They ignore any retired token inside JSON and mask the separate value before export or use. Rotate both sides together and verify the read-only preflight before transactional tests. The preflight first checks the configured flow gate using an empty request that cannot issue a session, then checks the existing allowlisted fixture identities and role-scoped sessions.

The committed example is a template only; never put real tokens, passwords or personal test-user details in source control.

The target must explicitly be the owner-designated staging environment. Authenticated OTP tests require the dedicated staging-only OTP capture configuration, allowlisted synthetic identities, external email suppression confirmation and the protected capture token. Until all safeguards are present, authenticated OTP tests skip rather than dispatching real customer email. These tests run only in trusted scheduled or manually dispatched workflows, never on untrusted pull-request code.

## Mutation safety

- Verify the Oracle target and schema identity before any test that creates or mutates records.
- Use synthetic identities and run-scoped fixtures.
- Cleanup must be restricted to the exact run ID and approved fixture ownership. The secondary rollback seller uses a uniquely linked, suspended, non-admin synthetic owner (reserved invalid email, non-dialable phone, exact run marker). Cleanup validates its identity and absence of unrelated references before deleting the owner after its run-owned seller; any mismatch rolls back.
- Shared health/smoke checks remain read-only.
- Never run destructive reset scripts or broad cleanup against an unverified database.
- Do not expose OTPs, bearer tokens, Oracle credentials or personal data in logs or artifacts.

## Evidence

For each meaningful staging run, record the tested SHA, frontend/backend deployment SHAs, target environment, whether Oracle-backed transactions executed, and passed/failed/skipped results. A skipped test is not a pass. CI success does not prove external email delivery, SMS delivery, OCR accuracy, malware scanner availability, bank refund settlement or legal compliance.


## Current workflow inventory (6 December 2026)

The repository currently defines these GitHub Actions workflows under `.github/workflows/`:

| Workflow | Purpose / safety boundary |
|---|---|
| `e2e-login.yml` | Browser login and portal E2E entry workflow |
| `phase1-staging-transactional-e2e.yml` | Staging transactional lifecycle E2E; requires verified staging configuration and run-scoped synthetic fixtures |
| `staging-role-fixture-preflight.yml` | Readiness/preflight for role-specific staging fixtures |
| `staging-buyer-token-smoke.yml` | Buyer token smoke workflow; inspect exact run mode before use |
| `oracle-staging-portal-handoff-concurrency.yml` | Oracle staging portal-handoff concurrency checks |
| `oracle-staging-transaction-recovery.yml` | Oracle staging transaction recovery checks |
| `quality-gates.yml` | Repository quality gates |
| `security-scans.yml` | Security/dependency/source scanning |
| `ios-app-check.yml` | iOS app source/build check; not evidence of web portal readiness |

A workflow filename is not proof that it ran or passed. Record the exact workflow run, head SHA, environment, job conclusions and skipped/cancelled steps. Oracle/staging workflows are not permission to mutate shared data: inspect their guards and target configuration before dispatch. Use only the owner-designated shared staging environment with synthetic run-scoped fixtures for authorized mutating E2E. The web-first product scope does not imply iOS release readiness.
