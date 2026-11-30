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

Authenticated role tests require the single GitHub Actions secret `E2E_STAGING_CONFIG_JSON`, containing the test identities and environment settings. The committed example is a template only; never put real tokens, passwords or personal test-user details in source control.

The target must explicitly be the owner-designated staging environment. Authenticated OTP tests require the dedicated staging-only OTP capture configuration, allowlisted synthetic identities, external email suppression confirmation and the protected capture token. Until all safeguards are present, authenticated OTP tests skip rather than dispatching real customer email. These tests run only in trusted scheduled or manually dispatched workflows, never on untrusted pull-request code.

## Mutation safety

- Verify the Oracle target and schema identity before any test that creates or mutates records.
- Use synthetic identities and run-scoped fixtures.
- Cleanup must be restricted to the exact run ID and approved fixture ownership.
- Shared health/smoke checks remain read-only.
- Never run destructive reset scripts or broad cleanup against an unverified database.
- Do not expose OTPs, bearer tokens, Oracle credentials or personal data in logs or artifacts.

## Evidence

For each meaningful staging run, record the tested SHA, frontend/backend deployment SHAs, target environment, whether Oracle-backed transactions executed, and passed/failed/skipped results. A skipped test is not a pass. CI success does not prove external email delivery, SMS delivery, OCR accuracy, malware scanner availability, bank refund settlement or legal compliance.
