# Testing and release — consolidated reference

> Consolidates staging regression, E2E setup, transactional fixtures and test-variable guidance. A skipped or unavailable check is not a pass. Record exact commit, deployment and run IDs for release evidence.



---

## Source: `STAGING-REGRESSION-TESTS.md`

# Staging End-to-End Regression Checklist

Environment: **the single deployed environment, designated staging by the owner**. There is no separate production or staging deployment to switch between; the public site/domain and Render API are used as staging. Confirm the frontend deployment, Render service, and configured Oracle target before running mutating tests. Treat all data on this single environment as staging test data, and do not assume environment isolation.

## Environment and safety gate

Before test execution, record:
- UTC timestamp, frontend deployment ID/URL and commit SHA.
- Render service/deployment ID and commit SHA.
- Oracle schema/database identity verified from approved, sanitized deployment configuration or a read-only database identity check. Never output host secrets, wallet data, passwords, tokens, OTPs, or user PII.
- Owner confirmation that the single deployed environment is staging and that scoped staging cleanup is authorized.

The one-time Flyway migration `V13__reset_staging_test_data.sql` is destructive. It deletes business/test records and retains selected admin accounts before reseeding Daily Help catalogue rows. It is **not** a routine regression test. Never edit an applied migration; any correction must use a new versioned migration. Do not rerun or repair V13 simply to clear an application defect.

## Execution record

Record each case as PASS, FAIL, or BLOCKED with sanitized evidence. A green build or health response is not proof of end-to-end behavior. Never log OTP values or authentication secrets.

| ID | Area | Test | Expected result | Status |
|---|---|---|---|---|
| STG-001 | Availability | API health and DB readiness | Health reports application and database ready | Pending |
| STG-002 | Schema | Inspect Flyway history read-only | V13 is successful; no failed/pending migration | Pending |
| AUTH-001 | Login | Request an email OTP once | One request succeeds; no duplicated request | Pending |
| AUTH-002 | Login | Submit current user-provided OTP once | Session is created, expected role is selected | Pending |
| AUTH-003 | Session | Open My Account and navigate away/back | Session remains valid | Pending |
| AUTH-004 | Login | Wrong, expired, and reused OTP | Rejected with clear response; no new session | Pending |
| BUY-001 | Catalogue | Search products and open details | API-backed catalogue responds without 5xx | Pending |
| BUY-002 | Cart | Add/remove items and change quantities | Cart and totals remain consistent | Pending |
| BUY-003 | Checkout | Place one synthetic test order | One persisted order is created; canonical server order ID is retained | Pending |
| BUY-004 | Tracking | Refresh/reopen the order | Same order and persisted status are returned; no duplicate order | Pending |
| SELL-001 | Seller | Load orders as approved seller | Only that seller's orders are visible | Pending |
| SELL-002 | Seller | Mark synthetic order accepted then ready for pickup | Server validates and persists lifecycle transitions | Pending |
| DEL-001 | Delivery | Pending agent requests pickup jobs | Denied until agent is ACTIVE | Pending |
| DEL-002 | Delivery | Active agent loads available jobs | READY_FOR_PICKUP orders appear | Pending |
| DEL-003 | Delivery | Claim an available synthetic order | Canonical order is assigned to one agent; a competing claim is rejected | Pending |
| DEL-004 | Delivery OTP | Enter correct four-digit OTP on the dashboard | Browser permits numeric input; backend accepts persisted OTP for exact order/agent | Pending |
| DEL-005 | Delivery OTP | Read back the order after success | Server status is DELIVERED; COD is PAID; payout/trip updates occur once | Pending |
| DEL-006 | Delivery OTP | Replay the same OTP after delivery | Rejected; no additional payout or trip count | Pending |
| DEL-007 | Delivery OTP | Submit incorrect or malformed OTP | Rejected without changing order status or payout | Pending |
| DEL-008 | Delivery OTP | Submit correct OTP as a different agent | Forbidden; no order mutation | Pending |
| DEL-009 | Delivery | Resend OTP then submit old code | Old code rejected, newest persisted OTP accepted; resend cooldown enforced | Pending |
| HELP-001 | Daily Help | Load service catalogue and availability | Active service catalogue and eligible slots returned | Pending |
| HELP-002 | Daily Help | Book available slot using synthetic buyer/provider | Booking and slot reservation commit together | Pending |
| HELP-003 | Daily Help | Attempt concurrent duplicate booking | At most one booking succeeds | Pending |
| HELP-004 | Daily Help | Professional updates slots/availability | Customer view reflects persisted availability | Pending |
| ADMIN-001 | Admin | Load analytics and review service logs | No unhandled exception/5xx | Pending |
| ADMIN-002 | Admin | Approve/reject synthetic seller or delivery agent | Only authorized admin can make permitted transition | Pending |
| PROFILE-001 | Profile | Add/update address and reload | Address changes persist | Pending |
| PROFILE-002 | Profile | Account with multiple saved addresses | All persisted addresses load and stay present after refresh/session restore | Pending |
| REG-001 | Regression | Review sanitized backend logs and API responses | No unexpected 5xx, auth drift, secrets, or OTPs in logs | Pending |

## Test data and workflow

1. Use dedicated staging-only synthetic accounts and records. Avoid real payments, real customers, and real SMS/email delivery unless specifically intended.
2. Use the UI and documented authenticated API flow, preserving the canonical order ID from server responses. Do not read, print, or commit OTPs from raw logs.
3. Capture status codes, response shape, order status, and non-sensitive record identifiers only.
4. For any failure, add a regression test reproducing it, fix the cause, run focused tests then the full frontend/backend checks, and repeat the failing scenario.
5. After any change, verify the actual deployed frontend and backend commit. A Vercel READY or Render LIVE badge alone does not establish the end-to-end flow is working.

## Current known fix

The delivery dashboard's four-digit regex was over-escaped, causing valid numeric OTPs to fail client-side before the server call. PR #36 corrected it and added backend unit tests for successful verification/payout, incorrect OTP rejection, and assignment ownership. Those automated checks passed before merge. The full staging user-interface-to-Oracle flow remains to be executed and recorded as above.

The Render startup logs subsequently confirmed that Flyway validated 13 migrations, reported schema version 13, and found no migration pending on the currently deployed Oracle schema. This is a sanitized startup-log confirmation of V13/schema level; it is not an independent check of the database's staging-vs-production identity. The API health controller currently returns a static database label, so that endpoint alone must not be used as proof of Oracle target identity.

The currently observed deployment SHA is `b970c391b040596128236fbb20be62a6e3cdff15` on both the LIVE Render service and the READY Vercel custom-domain deployment metadata. GitHub frontend and backend checks for this SHA passed.


## Staging reset and delivery OTP status — 11 October 2026

### Staging database reset / V13
The owner reports that staging data was cleaned and Flyway V13 was executed. The repository's intended migration is `V13__reset_staging_test_data.sql`; it is a one-time destructive **data reset**, not a schema reset. It disables Oracle parallel DML, clears business/workflow/test records, retains designated admin accounts, and reseeds the standard Daily Help catalogue. Never edit or rerun an applied migration to fix application defects. The execution report still needs read-only confirmation from `flyway_schema_history` and a sanitized database/schema identity; do not infer it from a healthy API response alone.

### Delivery OTP
- PR #36 was merged. It corrected the over-escaped browser regex, and focused OTP tests plus full backend verification passed before merge.
- Subsequent `main` commit `b970c391b040596128236fbb20be62a6e3cdff15` adds awaited server-authoritative delivery claiming and further tests for leading-zero OTP, malformed input, replay protection, and payout idempotency.
- Render deployment `dep-db5b5u15efls73ah5cj0` is LIVE on that commit. The Vercel custom-domain lookup also reports READY on that commit.
- Code-level checks passing do not constitute end-to-end proof. Complete the DEL-002 through DEL-009 cases using a dedicated staging buyer, seller, and active delivery agent; preserve the canonical order ID; verify the persisted OTP-to-order assignment; check server status read-back after success; and ensure invalid/replayed codes do not change payout or trip counts.
- Never log or publish OTP values, bearer tokens, raw authentication payloads, Oracle wallet/configuration secrets, or personal data.

### Release safety caveat
The checked Render account currently lists one web service on `main`, and no dedicated staging service is separately identified in the account metadata. The owner has stated that this is staging; before any end-to-end test that creates/mutates data, capture the approved staging Oracle target/schema identity from a safe configuration source or read-only database identity query. Do not run destructive resets or mutating end-to-end tests against an unverified target.


## Live staging validation run — 11 October 2026

### Observed deployment state
- GitHub main was at `a13681489990fe2d0910135845b420c49933b366` at the start of this review.
- Vercel custom-domain deployment metadata reports READY on that same frontend commit.
- Render service `srv-db0fv9egekts739hfa6g` reports LIVE on backend commit `b970c391b040596128236fbb20be62a6e3cdff15`.
- The two deployments are not built from the same commit. Treat this as a staging release skew and record it in each test result.
- Render application startup logs show Flyway validated 13 migrations and current schema version 13, with no migration pending. This confirms Flyway's reported level on the connected schema but does not, by itself, prove that schema is isolated staging.
- The latest scheduled endpoint smoke workflow passed; it is read-only and is not an order-level E2E test.

### Deployment/configuration gate
The owner has stated that the currently tested environment is staging. Before creating or mutating synthetic records, verify the Oracle target using a safe, read-only identity query or approved deployment configuration. Never print the TNS URL, wallet path contents, credentials, tokens, or PII. The repository currently lists a single Render service on `main`, so do not infer environment isolation from the service name.

### OTP-specific proof that is still outstanding
Record each as PASS/FAIL/BLOCKED after a real staging run:
- [ ] Delivery UI accepts four numeric digits, including a leading zero.
- [ ] Claim response is awaited; failed/conflicting claim does not optimistically update local status.
- [ ] Backend maps OTP to the exact server-generated order ID and persisted row.
- [ ] Correct OTP for the assigned active agent transitions the order to DELIVERED.
- [ ] COD payment state becomes PAID and payout/trip counters change once.
- [ ] Wrong/malformed OTP, wrong agent, and post-delivery replay do not mutate order/payout.
- [ ] Resend rotates persisted OTP and enforces cooldown; old OTP fails.
- [ ] Read the order back from the server after each state-changing step.
- [ ] Delete only records marked as synthetic by this run, using an approved scoped cleanup procedure (never V13 as a test cleanup loop).

Do not mark these cases passed based on unit tests, health status, or deployment badges alone.


## Run update — 11 October 2026 (after commit 64bd645)

### Verified deployment and CI
- Render service is LIVE on backend commit `64bd645f55437cf23977ebf5b2ceeef8dc6e2510`; the service completed startup and logged `Started KuraliBazaarApplication`.
- Vercel deployment `dpl_CGS929cKJeF36S4eUENYwHxaDjyx` is READY on the same `64bd645` main commit, with the site's aliases attached.
- Render logs show no error/exception lines at startup, but the connected log feed returned no request access logs for the observation interval, so no successful public /health request is claimed from that evidence.
- GitHub Actions run [38112645576](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/38112645576) passed: frontend type checks, OTP validator regression, frontend build, focused delivery/health/address/Daily Help tests, and the full backend `mvn clean verify` suite.

### Additional automated coverage
- PR #42 adds test cases for loading multiple persisted addresses in repository order without rewriting saved rows, refusing updates to an address that belongs to another user, and changing the default address while syncing the primary address fields.
- The focused CI gate now includes `BuyerAddressServiceTest` and `DailyHelpServiceTest` as well as delivery OTP/tracking and health tests.
- PR #42 is a test-only change set and is currently open; tests passed on its head commit. No live service deployment was triggered by this PR because it has not been merged.

### Runtime execution record (do not infer PASS from unit tests)
| ID group | Result | Evidence / blocker |
|---|---|---|
| DEPLOY-001 | PASS | Render LIVE, Vercel READY on commit `64bd645` |
| CI-001 | PASS | Frontend checks/build and focused + full backend suite in Actions run 38112645576 |
| STG-001 | BLOCKED | No live HTTP request result was returned by the available runtime tools; a healthy startup log is not an HTTP health response |
| STG-002 | PARTIAL | Startup logs state Flyway validated 13 migrations and schema was at V13; not a fresh read-only `flyway_schema_history` query in this run |
| AUTH-001–004 | BLOCKED | No verified admin session or current OTP was available to this run |
| BUY-001–004 | BLOCKED | No admin-authenticated test harness/session and scoped synthetic order fixture available |
| SELL-001–002 | BLOCKED | Requires authenticated seller/test order workflow; not run |
| DEL-001–009 | BLOCKED | Unit regressions pass; live buyer-to-seller-to-active-agent OTP, persisted state read-back and payout verification not run |
| HELP-001–004 | BLOCKED | Unit Daily Help tests pass; authenticated user/provider booking lifecycle not run live |
| ADMIN-001–002 | BLOCKED | Admin routes require ROLE_ADMIN and a valid session; no session was supplied to this run |
| PROFILE-001–002 | BLOCKED | Service-level address regressions pass; live authenticated account screen and multiple-address reload not run |
| CLEANUP | NOT RUN | No broad deletion. V13 is a destructive one-time migration, not routine cleanup. No scoped synthetic record set was created by this run |

### Runtime safety gates still open
1. Configure the repository variable `KURALI_STAGING_API_BASE_URL` to the verified staging API base URL. Scheduled smoke run 38112156596 failed at the explicit missing-variable gate before issuing an HTTP request.
2. Run one read-only DB/schema identity query through an approved access path to confirm target/schema identity and V13 history before any mutation. Do not print connection strings, wallet information, secrets or PII.
3. Provide/use the existing admin account's normal login/OTP in the staging UI to establish an admin session; do not bypass OTP or manufacture an auth token.
4. Use only run-tagged synthetic records and scoped cleanup; never re-run V13 as cleanup.
5. For live order delivery E2E, create a synthetic buyer order, advance seller state, assign one active agent, verify correct/wrong/replayed OTPs, then read back order/payment/payout/trip state from APIs before cleaning only that run's fixtures.


## Environment model correction — 11 October 2026

The owner confirms there is **one deployed environment and it is staging**. There is no separate production environment or separate staging environment. The public website/custom domain and the Render API represent the same staging deployment and must be treated as staging for this work. Earlier references requiring production/staging isolation or a separate staging URL are superseded by this owner clarification.

- Do not block the workflow waiting for a nonexistent second environment.
- Keep the smoke test read-only by default.
- Use the known staging API base only after checking that it matches the owner's current single deployed API; do not use a missing variable as the sole blocker when the canonical API base is already documented.
- Never rerun V13 just to clean records; cleanup must be scoped to the synthetic records created by a specific run.
- Live authenticated actions still require a valid admin session established through the normal login/OTP path. Do not fake or bypass an admin token.

### Live authenticated E2E status
Automated unit/build tests passed in Action run 38112710952. This does **not** prove the UI-to-Oracle order, payout, address-screen or Daily Help journeys; those cases remain outstanding until the app is exercised with the real staging admin session and test fixtures.



---

## Source: `STAGING_E2E_SETUP.md`

# Staging E2E setup

This configuration enables Playwright to sign in with dedicated test identities by retrieving freshly generated OTPs from a protected, staging-only endpoint. The endpoint is disabled by default.

## Render environment variables

Set these on the backend service only after verifying that its Oracle connection points to the owner-designated staging environment:

- `E2E_OTP_CAPTURE_ENABLED=true`
- `E2E_OTP_CAPTURE_ENV=staging`
- `E2E_OTP_CAPTURE_TOKEN=<random secret of at least 32 characters>`
- `E2E_OTP_ALLOWED_IDENTIFIERS=<comma-separated normalized test email addresses>`

Use a generated secret, not a password reused elsewhere. Include only dedicated test identities in the allowlist. Do not add real customer identities. The OTP handoff is held in backend memory, expires after three minutes, is retrieved once, and is not written to logs or a database. It requires a matching header token and explicit staging environment marker. For allowlisted identities only, the backend suppresses external **email** delivery when this capture feature is safely enabled; the generated OTP is stored in the normal verification store and handed off through the protected capture endpoint. Non-allowlisted identities, SMS OTPs, and all identities outside this explicit staging configuration continue through normal delivery. OTP hashing, expiry, attempt limits, and one-time verification remain in place.

If the service restarts between OTP generation and retrieval, request a new OTP. This mechanism is not a production authentication feature; keep it disabled outside the designated staging environment.

## GitHub Actions configuration

In repository **Settings → Secrets and variables → Actions → Secrets**, configure exactly one secret named `E2E_STAGING_CONFIG_JSON`. Put the E2E environment marker, OTP capture token, suppression confirmation, five role identities, lifecycle opt-in, four lifecycle role tokens, synthetic fixture data, and optional Cloudflare report settings in this JSON. See [`E2E_VARIABLES_REFERENCE.md`](E2E_VARIABLES_REFERENCE.md) for the complete schema. Do not create separate GitHub Actions variables/secrets for these settings.

### JSON configuration and Render alignment

The JSON secret includes `E2E_ENVIRONMENT`, `E2E_OTP_CAPTURE_TOKEN`, the five role identities, `E2E_OTP_EMAIL_SUPPRESSION_CONFIRMED`, and all transactional lifecycle settings. The complete key list and sample JSON are in [E2E_VARIABLES_REFERENCE.md](E2E_VARIABLES_REFERENCE.md).

Keep these four backend runtime settings on Render because the deployed Spring Boot service needs them independently of GitHub Actions:

- `E2E_OTP_CAPTURE_ENABLED=true`
- `E2E_OTP_CAPTURE_ENV=staging`
- `E2E_OTP_CAPTURE_TOKEN` — exactly the same random secret stored in the GitHub JSON
- `E2E_OTP_ALLOWED_IDENTIFIERS` — only normalized synthetic test email addresses

These Render settings cannot be replaced by a GitHub Actions JSON secret alone: GitHub Actions secrets are not automatically available to the running Render service. Keep the browser/API targets pinned in workflow code; the JSON cannot redirect tests to another host. The OTP-suppression and mutating-lifecycle flags are honored only for trusted scheduled/manual runs, never PR or push runs.

## Safety guarantees and current scope

- The protected readiness endpoint `GET /api/v1/e2e/otp/ready?identifier=<allowlisted-email>` must return 200 before the browser test sends an OTP. It returns 404 unless capture is safely enabled, the identity is allowlisted, and the shared token matches. This prevents tests from sending real OTP email when capture is misconfigured.
- The retrieval endpoint `GET /api/v1/e2e/otp/latest?identifier=<allowlisted-email>` exists only when `E2E_OTP_CAPTURE_ENABLED=true`; it returns 404 unless environment is `staging`, the allowlist is non-empty, and the shared token matches.
- Only allowlisted identities can have OTPs captured or retrieved.
- OTP retrieval is one-time, short-lived, and sent with `Cache-Control: no-store`.
- No business records are created by the OTP interface itself.
- Production API smoke checks remain read-only.
- Authenticated Playwright cases skip unless the staging marker, API URL, token and relevant test identity are configured.
- Current browser cases prove login/session behavior for each role identity; business-flow coverage (orders, delivery transitions and Daily Help bookings) should be added only with explicit run-tagged synthetic fixtures and safe cleanup. No destructive reset migration is part of this workflow.



---

## Source: `TRANSACTIONAL-E2E-FIXTURES.md`

# Transactional order and Daily Help E2E fixtures

The guarded Playwright suite is `e2e/order-daily-help-lifecycle.spec.ts`. It contains two mutating lifecycle tests: one COD order journey and one Daily Help booking journey. Both are skipped unless the trusted staging workflow explicitly enables them.

## Journeys and assertions

- **Order:** buyer negotiates a synthetic product price; seller counters; buyer accepts; replayed acceptance is rejected; a later rejected offer does not overwrite the agreed price; buyer places a COD order with reconciled totals; seller accepts and marks ready; two concurrent delivery claims produce exactly one winner; invalid delivery OTP is rejected; valid OTP completes delivery; replayed OTP is rejected; buyer and seller histories reconcile.
- **Daily Help:** buyer submits two concurrent bookings for one synthetic slot; exactly one succeeds; the assigned professional marks ARRIVING and READY_TO_START; invalid start OTP is rejected; valid OTP starts the timer; replayed start and completion transitions are rejected; the buyer reads back the completed booking.
- **Cleanup:** each test uses a unique run ID. The afterEach cleanup endpoint must confirm the run ID and non-negative deletion counts. When fixture provisioning succeeded, only the run-owned synthetic product, service, slot and rollback seller are removed, along with run-tagged order, booking, chat, messages and sessions. Cleanup must fail closed if tagged relationships are unsafe or inventory restoration is ambiguous.

## Shared identity and pre-existing profiles

The five role identity settings `E2E_BUYER_IDENTITY`, `E2E_SELLER_IDENTITY`, `E2E_DELIVERY_IDENTITY`, `E2E_PROVIDER_IDENTITY` and `E2E_ADMIN_IDENTITY` must all resolve to the same email. `E2E_FLOW_BUYER_EMAIL` must match it. Each role-scoped token exchange asserts that the authenticated user is that email and that the returned role set contains BUYER, SELLER, DELIVERY, PROFESSIONAL and ADMIN.

The seller and delivery-agent profile IDs are pre-existing dedicated staging profiles configured as `E2E_FLOW_SELLER_ID` and `E2E_FLOW_DELIVERY_AGENT_ID`. The professional profile is resolved by the backend from the shared account identity; there is no separate `E2E_FLOW_PROFESSIONAL_ID` setting. All three profiles must belong to the same `USERS.USER_ID` as the shared account and must already be in the required approved/active/verified and available states. These pre-existing role profiles are not deleted by cleanup and do not need artificial `E2E-` prefixes.

## Safety gate and required secret

The workflow is `.github/workflows/phase1-staging-transactional-e2e.yml`. It is manual-dispatch only and requires `confirm_staging_mutations=true`; the default is false. It pins the target to the designated HTTPS staging API and requires a successful database-backed `/health` check before any lifecycle test starts. It checks out the exact GitHub revision selected for the workflow dispatch (`github.sha`), rather than silently checking out `main`.

The single GitHub Actions secret `E2E_STAGING_CONFIG_JSON` must contain these keys:

- `E2E_ENVIRONMENT` = `staging`
- `E2E_TRANSACTIONAL_FLOWS_ENABLED` = `true`
- `E2E_OTP_EMAIL_SUPPRESSION_CONFIRMED` = `true`, only after OTP suppression has been verified in Render
- `E2E_OTP_CAPTURE_TOKEN` (at least 32 characters; must exactly match the Render capture token)
- `E2E_FLOW_AUTH_TOKEN` (at least 32 characters)
- All five role identity keys listed above, using the same email
- `E2E_FLOW_BUYER_PHONE` and `E2E_FLOW_BUYER_EMAIL`
- `E2E_FLOW_SELLER_ID` and `E2E_FLOW_DELIVERY_AGENT_ID`

The workflow masks secret values and never prints them. Never commit tokens or share them in chat. Render OTP capture must be staging-only and allowlisted only for the dedicated synthetic E2E email. Do not set the suppression-confirmed flag until the Render configuration and exact token match have been checked.

## Staging data boundaries

- COD only; no real payment gateway is invoked.
- Test addresses explicitly say do not deliver / do not visit. No physical delivery or service visit is initiated.
- Run-created catalogue/service/slot fixtures carry the run ID and are validated as synthetic by the backend. Existing seller, delivery-agent, professional and user profiles are not created, promoted or deleted by these tests.
- Cleanup is scoped to the exact run ID. It must not truncate tables or delete by date, status, account, or broad prefix.
- PR/push checks remain read-only. The mutating suite is a separately gated staging operation.
- Concurrency assertions cover duplicate delivery claims and competing Daily Help slot bookings in this suite. They are not a substitute for broader production-scale load or Oracle race testing.



---

## Source: `E2E_VARIABLES_REFERENCE.md`

# KuraliUpdates E2E configuration reference

This document describes the single GitHub Actions JSON secret for testing/staging and the separate Render backend runtime settings. Never commit credentials or tokens.

## Where configuration lives

1. **GitHub Actions:** Repository → **Settings → Secrets and variables → Actions → Secrets**. Use only `E2E_STAGING_CONFIG_JSON` for this workflow's testing/staging settings.
2. **Render backend environment:** Render Dashboard → the KuraliUpdates Bazaar backend service → **Environment**. These settings control the protected staging-only OTP capture endpoint and email suppression.
3. **Workflow-defined values:** Some values are hard-coded or derived in `.github/workflows/e2e-login.yml`; do not create duplicate repository settings for them unless this document explicitly says so.

The main browser E2E workflow runs read-only on PR/push and supports scheduled or manually dispatched runs. Transactional execution requires an explicit manual opt-in or an enabled trusted schedule. The dedicated Phase 1 transactional workflow additionally requires `confirm_staging_mutations=true`. Both are pinned to the designated staging frontend `https://bazaar.kuraliupdates.com` and API `https://kuraliupdates-bazaar.onrender.com/api/v1`. Do not point E2E at real customer/production data.

## A. Single GitHub Actions staging/test setting

In repository **Settings → Secrets and variables → Actions → Secrets**, configure exactly one secret for the GitHub Actions testing/staging configuration:

- `E2E_STAGING_CONFIG_JSON`

It contains the five shared role identities, OTP capture token, shared flow-auth token, buyer contact details, and the seller/delivery profile IDs. Cloudflare report publishing is configured separately through repository variables/secrets; do not put Cloudflare credentials in this JSON.

Use this JSON shape and replace placeholders with actual dedicated staging values. Boolean flags must be JSON booleans, not strings. The manual transactional input defaults to off; the secret flag enables scheduled transactional runs only.

```json
{
  "E2E_ENVIRONMENT": "staging",
  "E2E_OTP_CAPTURE_TOKEN": "<same random secret configured in Render>",
  "E2E_OTP_EMAIL_SUPPRESSION_CONFIRMED": true,
  "E2E_TRANSACTIONAL_FLOWS_ENABLED": true,
  "E2E_FLOW_AUTH_TOKEN": "<random staging-only token, at least 32 characters>",
  "E2E_BUYER_IDENTITY": "<same shared five-role staging email>",
  "E2E_SELLER_IDENTITY": "<same shared five-role staging email>",
  "E2E_DELIVERY_IDENTITY": "<same shared five-role staging email>",
  "E2E_PROVIDER_IDENTITY": "<same shared five-role staging email>",
  "E2E_ADMIN_IDENTITY": "<same shared five-role staging email>",
  "E2E_FLOW_BUYER_PHONE": "<phone belonging to the same shared five-role account>",
  "E2E_FLOW_BUYER_EMAIL": "<same shared five-role staging email>",
  "E2E_FLOW_SELLER_ID": "<seller profile ID linked to the shared user ID>",
  "E2E_FLOW_DELIVERY_AGENT_ID": "<delivery-agent profile ID linked to the shared user ID>"
}
```

Safety behavior:
- All five role identity fields must contain the same email address. The API must report BUYER, SELLER, DELIVERY, PROFESSIONAL and ADMIN for that exact account; the preflight fails if any role is missing. The email values are never printed in logs. The buyer contact email must be the same email, and the buyer phone must belong to that account.
- The seller, delivery-agent and professional profile records must all be linked to the same USERS.USER_ID as that email. The professional profile is resolved from the shared identity at runtime, not from a separately copied profile ID.
- The main browser E2E logs in once with the shared account, then verifies all five portal switches in the same session. It intentionally does not send five separate OTPs to one address, which would test OTP cooldowns rather than multi-role authorization. Manual transactional execution defaults to off and requires explicit opt-in; the dedicated Phase 1 workflow separately requires confirmation of staging mutations.
- The workflow pins the frontend to `https://bazaar.kuraliupdates.com` and the API to `https://kuraliupdates-bazaar.onrender.com/api/v1`; the JSON cannot override these hosts.
- OTP suppression confirmation and mutating lifecycle tests are effective only on trusted manual/scheduled runs. PR/push runs cannot enable them through JSON.
- Set `E2E_OTP_EMAIL_SUPPRESSION_CONFIRMED` to `true` only after verifying the Render OTP capture token matches, the allowlist contains only the shared synthetic test email, and that identity receives no real OTP email.
- Seller and delivery-agent profile IDs must identify the pre-provisioned staging profiles returned by the shared account's authenticated `/sellers/me` and `/delivery/me` endpoints. The professional profile is resolved from the same account at runtime; no separate professional ID secret is used. The fixture service rejects profiles whose `USER_ID` differs from the shared account. Run-created product, rollback products, Daily Help service and future one-hour slot are E2E-prefixed, run-tagged synthetic fixtures.
- Tokens and identities are secret values. Never commit this JSON, print it in logs, or paste it into issues or chat.

## C. Render backend environment variables for OTP capture

Set these on the **KuraliUpdates Bazaar backend service** in Render, only after verifying the service's database connection is the designated staging database.

| Name | Value/format | Purpose |
|---|---|---|
| `E2E_OTP_CAPTURE_ENABLED` | `true` | Enables the staging-only capture service. Keep disabled outside staging. |
| `E2E_OTP_CAPTURE_ENV` | `staging` | Environment marker required by the endpoint's fail-closed checks. |
| `E2E_OTP_CAPTURE_TOKEN` | Random secret, at least 32 characters | Authenticates requests to the protected endpoint. Must exactly match the `E2E_OTP_CAPTURE_TOKEN` field inside GitHub secret `E2E_STAGING_CONFIG_JSON`. |
| `E2E_OTP_ALLOWED_IDENTIFIERS` | Comma-separated normalized synthetic test email addresses | Only these email identities may use captured OTPs and have external email delivery suppressed. Do not add real customer identities. |

For allowlisted email identities, the backend captures the OTP in memory with a short expiry and suppresses external email only when the feature is safely configured. OTP capture is one-time and protected by a matching token. A backend restart may clear an OTP before retrieval, requiring a fresh request. SMS and non-allowlisted identities continue through normal delivery.

Do **not** set `E2E_OTP_EMAIL_SUPPRESSION_CONFIRMED=true` until you have verified that the Render settings are deployed, the token matches GitHub, the allowlist contains only synthetic test identities, and no email is sent for those identities.

## D. Workflow-defined values (not repository variables)

| Name | Value/behavior |
|---|---|
| `E2E_BASE_URL` | Set by the workflow to `https://bazaar.kuraliupdates.com`; staging frontend is pinned. |
| `E2E_API_BASE_URL` | Fixed to `https://kuraliupdates-bazaar.onrender.com/api/v1`; it is pinned in workflow code and cannot be overridden by JSON. |
| `CI` | Set to `true` in the browser job. |
| `SMOKE_READINESS_TIMEOUT_MS` | `360000`; read-only smoke readiness wait. |
| `SMOKE_RETRY_INTERVAL_MS` | `10000`; read-only smoke retry interval. |
| `SMOKE_TIMEOUT_MS` | `45000`; read-only smoke request timeout. |
| `E2E_OTP_EMAIL_SUPPRESSION_CONFIRMED` (effective value) | Read from JSON boolean and honored only for `schedule` or `workflow_dispatch`; false on PR/push. |
| `E2E_TRANSACTIONAL_FLOWS_ENABLED` (effective value) | Read from JSON boolean and honored only for `schedule` or `workflow_dispatch`; false on PR/push. |
| `E2E_BASE_URL` host guard | Rejects any host other than `bazaar.kuraliupdates.com`. |
| API host guard | Rejects any API other than `kuraliupdates-bazaar.onrender.com/api/v1`. |

## E. Test behavior and operational checklist

- The normal browser run can be green while transactional tests are skipped. Check the Playwright report for each test's passed/skipped/failed status.
- Order flow: synthetic checkout → seller acceptance/ready → delivery claim → invalid OTP rejected → valid OTP completes delivery → buyer/seller histories reconcile.
- Daily Help flow: synthetic slot booking → professional arrival/ready → invalid OTP rejected → valid OTP starts timer → completion → buyer history reconciles.
- Transactional tests use unique run IDs and automatically invoke guarded run-scoped cleanup in Playwright `afterEach`, including on test failure. Cleanup must validate run-tagged relationships before deleting and report exact counts. If cleanup fails, treat the run as failed and inspect the report; never manually delete unrelated records.
- The workflow uses a single concurrency lane to avoid simultaneous tests sharing OTP cooldowns and staging identities.
- PR and push runs do not enable mutating lifecycle flows. No PR deployment should be triggered. Docs-only changes are excluded from CI by workflow path filters.
- Production/read-only smoke checks must remain read-only. Do not use real customer accounts or real customer records as fixtures.

## F. Where to find the canonical implementation

- Workflow: `.github/workflows/e2e-login.yml`
- OTP setup: `docs/STAGING_E2E_SETUP.md`
- Transaction fixtures: `docs/TRANSACTIONAL-E2E-FIXTURES.md`
- E2E overview: `E2E_TESTING.md`
- Lifecycle test: `e2e/order-daily-help-lifecycle.spec.ts`
- OTP capture implementation: `backend-java-spring` (search for `E2eOtpCaptureService` and `E2eOtpController`)
