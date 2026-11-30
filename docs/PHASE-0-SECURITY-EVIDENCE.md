# Phase 0 security and transaction evidence — consolidated

> Retains source authorization matrix, execution status, formal evidence and transaction-write inventory. Historical evidence must be revalidated against the current commit and environment.



---

## Source: `PHASE-0-ENDPOINT-AUTHORIZATION-MATRIX.md`

# Phase 0 — Endpoint authorization and state inventory

**Audit date:** 2026-11-20
**Scope:** Static source review of Spring MVC controllers, security filter chain, session filter, ownership checks and cross-origin headers. This is an implementation inventory, not a penetration-test certification.

## Route policy

The current Phase 0 branch uses explicit public method/path matchers. All routes not listed below require an authenticated session. /admin/** additionally requires ROLE_ADMIN.

| Route family | Public entry points | Protected operations / enforcement |
|---|---|---|
| Health and API docs | GET /health, /health/live, OpenAPI and Swagger GET paths | No user data; readiness checks datasource |
| Authentication | POST /auth/send-otp, /auth/registration-check, /auth/verify-otp, /auth/portal-handoff/redeem | Portal handoff creation, current profile, role list, onboarding status, profile/address changes and logout require session |
| Buyer | GET /buyers/products/search | Order creation/checkout require session; pickup confirmation and order tracking verify the owning buyer |
| Seller | POST /sellers/register is legacy and returns 410 | /sellers/me/** and seller document upload/list require an authenticated SELLER-scoped session plus profile/resource ownership; admin document routes require ROLE_ADMIN |
| Delivery | No supported public registration endpoint | /delivery/** requires an authenticated DELIVERY-scoped session; service verifies agent ownership and active approval |
| Daily Help | GET /daily-help/services, /daily-help/availability | Booking requires BUYER role; professional profile, slot, job and earnings routes require PROFESSIONAL role and profile ownership; booking reads verify buyer/professional ownership |
| Tracking | None | Location updates require DELIVERY role, active session, linked agent ownership and ACTIVE status. Order tracking requires BUYER role for the owning buyer or DELIVERY role for the assigned active rider; delivery OTP is buyer-role only |
| Bargaining | None | /negotiations/** requires session; service resolves chat participant ownership and role |
| Seller onboarding leads | POST create, send contact OTPs, verify contact and callback | Applicant endpoints use high-entropy lead IDs and configured OTP checks; admin lead list/update/notes are under /admin/** |
| Seller documents | None | Seller upload/list require authenticated seller; document admin list/download/scan/verification paths are under /admin/** |
| Registration OTP policy | GET /seller-registration/otp-settings, GET /registration/otp-settings | Admin read/history/update paths are under /admin/** |
| Seller service radius | GET /seller-service-area | PUT is explicitly checked for ROLE_ADMIN in controller |
| Search analytics | POST /analytics/search | Public event ingestion; user attribution comes only from authenticated principal, never request-body userId |
| Staging E2E helpers | /e2e/** is route-permitted | Each helper fails closed unless explicitly staging-configured with a strong constant-time shared-secret check; auth helper also requires configured synthetic identities; cleanup validates run-tagged records before writes |

## Changes carried in this branch

1. Default-deny route policy with method-specific public allowlist and admin role enforcement.
2. Regression tests for public route access, protected unknown routes, valid/invalid sessions and non-admin rejection.
3. CORS now allows the custom headers used by the UI and run-scoped tests: X-Active-Role, X-E2E-Run-Id, X-E2E-Flow-Token and X-E2E-OTP-Token.
4. Search analytics ignores client-supplied identity; only a verified UserEntity session principal is attributed.
5. Delivery live-location updates now reject profiles not in ACTIVE status, even if a session token is otherwise valid.
6. Portal handoff uses a shared Oracle table in Flyway V31. It generates a 256-bit random code, stores only its SHA-256 digest, and consumes it with one conditional database update. Consume runs in REQUIRES_NEW so a later session/role rejection cannot roll back the one-time consume.
7. Every newly issued OTP session is bound to its verified/requested portal role in `USER_SESSIONS.ACTIVE_ROLE` (Flyway V35). A redeemed handoff creates a distinct session scoped to the target role, with expiry no later than the source session. The source session's role is not changed.
8. Seller and delivery controllers/services enforce the active session role separately from profile ownership. Tracking checks role and ownership before exposing buyer or rider data; seller document access requires SELLER role or administrator role according to route.

## Outstanding authorization and abuse controls

- Public seller lead endpoints now apply persistent, identifier-scoped Oracle rate budgets: lead creation is limited to 3/hour for the normalized email+phone pair and independently for email and phone; OTP send is 3/hour per lead; verification is 10/15 minutes per lead; callback requests are 2/day per lead. ApiRateLimitService stores only a SHA-256 bucket key. These are not per-IP limits or CAPTCHA, so network-level abuse controls remain an open follow-up. Controller tests assert that a rejected budget prevents the lead/OTP service from being invoked.
- Existing-lead lookup behavior can reveal that a matching email/phone pair has an active lead and returns its lead ID. Review enumeration and applicant-name update semantics before public launch.
- Public search analytics now applies a persistent fixed-window budget of 600 events/minute per anonymous remote IP and 300/minute per authenticated user. Query text is normalized and capped at 255 characters, and the client-supplied userId is ignored. Controller regression tests assert that a rejected rate-limit decision prevents persistence. The anonymous budget is still relatively permissive, and retention/deletion policy plus proxy-aware source-IP validation remain open.
- Method-level ownership regressions currently cover buyer order tracking, pickup confirmation, cancellation and order history; seller product update/delete and order status; delivery assignment/location/tracking; Daily Help booking reads and lifecycle actions; and bargaining message/offer/notification paths. These are predominantly mocked service/controller tests and do not prove Oracle row ownership under concurrent requests.
- Daily Help professional slot cancellation now has a negative ownership regression: a professional cannot cancel another profile's slot, and the slot is not persisted as changed. Exact-head CI is required for this new test.
- Remaining IDOR work: enumerate and verify every identifier-bearing operation against its authenticated principal/profile, including less-used read, delete and administrative paths. Add DB-backed owner-isolation coverage where repository query behavior is part of the boundary; do not treat the listed regression subset as complete authorization certification.
- Role-isolation regression tests cover seller service reads, seller document uploads, delivery job controller access, delivery location updates and buyer tracking. Complete method-by-method authorization tests and DB-backed row-owner tests remain outstanding.
- Admin seller-lead and registration OTP-policy audit events now record the stable authenticated UserEntity.userId rather than Authentication.getName().
- Resource ownership remains the final authorization check for multi-profile accounts. Session role is now explicitly bound at login/registration or portal handoff; client role headers alone do not grant authority.
- E2E route permission is intentionally broad at the HTTP matcher but relies on controller-level fail-closed staging checks. Keep E2E secrets out of normal application environments and rotate them before production.
- Confirm CORS preflight behavior against every deployed frontend origin and custom header, not just the local MockMvc test.

## Verification boundaries

- Backend and frontend CI are required on the latest PR head.
- Database-backed readiness smoke and anonymous-access probes have passed on the shared staging deployment before V31 was added.
- V31 has not been applied to Oracle in this branch. Do not merge/deploy the new handoff persistence code until CI passes and the migration is validated through the normal staging deployment path.
- Browser coverage currently includes public portal/login checks; authenticated and transactional flows remain skipped until OTP capture and synthetic fixture configuration are explicitly approved.

## Multi-profile session role binding — 11 November 2026

Source review found a mismatch between Flyway V35's `ACTIVE_ROLE` column and runtime session creation: ordinary OTP registration/login sessions left it null, while handoff redemption returned the source session unchanged. `SessionAuthenticationFilter` then fell back to `USERS.ROLE`, which prevented a user with multiple profiles from using a handoff target role and could leave the source session's authority ambiguous across portal origins.

The fix creates new sessions with a validated role, and portal handoff redemption mints a new target-role session bounded by the source session expiry. Portal-specific login routes submit their intended role; the backend checks it against roles actually registered to the authenticated account. Tests cover target-role session creation, source-expiry preservation, rejection of unregistered target roles, and handoff returning the new token.

**Evidence boundary:** this is source and mocked-service/controller test evidence. No Oracle schema migration is added, no shared database was accessed, and no authenticated staging journey was run for this change.


## Admin audit actor refinement — 2026-11-06

The seller-lead update/note and registration OTP-policy update controllers now require an authenticated UserEntity principal and persist its stable userId as the audit actor. They no longer fall back to the generic ADMIN string or Authentication.getName(), which may not be a stable identifier for this principal type.


## Phase 1 — Bargaining chat ownership regression coverage (2026-11-06)

The bargaining service resolves each conversation by `CHAT_ID` and then compares the authenticated participant identity against the persisted owner:
- Buyer role: normalized authenticated account email must match `NEGOTIATION_CHATS.BUYER_EMAIL`.
- Seller role: authenticated email must resolve to an approved seller profile whose `SELLER_ID` matches the conversation's `SELLER_ID`.
- Only after participant ownership passes may message/offer lifecycle locks and writes occur.

Added `NegotiationChatServiceTest` regressions:
- An authenticated buyer cannot send a message to a conversation owned by a different buyer; the test verifies no lifecycle query or write occurs after denial.
- An authenticated seller cannot send a message to a conversation belonging to another seller store; the test verifies no lifecycle query or write occurs after denial.

**Evidence boundary:** these are service-level negative ownership tests using synthetic JDBC results. They do not replace Oracle integration tests, full read/list/notification IDOR coverage, or authenticated browser journeys.


### CI evidence — bargaining participant ownership tests

- Tested code head: `7bb45e4551d8b64e0a27e7b52d23b8729ab20836`.
- `NegotiationChatServiceTest`: 9 tests passed, 0 failures/errors/skips.
- Full backend Maven verification: 142 tests passed, 0 failures/errors/skips.
- Spring Boot verification, frontend lint/build and frontend regression checks passed.
- Browser E2E: 3 passed, 9 skipped; authenticated/transactional flows were not enabled for the PR event.
- Read-only smoke: 7 passed, 0 failed; `databaseHealthChecked=false`, so this run checked process liveness and anonymous guards only.
- No database-backed bargaining transaction, staging mutation or live Oracle concurrency proof is claimed.

## Admin approval-queue authorization — 7 November 2026

The Phase 1 staging E2E now includes a read-only role-boundary test for:
- `GET /admin/sellers/pending`
- `GET /admin/delivery/pending`
- `GET /admin/daily-help/helpers`

The test requires the trusted staging environment, the exact staging API URL, and configured ADMIN, BUYER and SELLER identities. ADMIN must receive HTTP 200; BUYER and SELLER must receive HTTP 401/403. The test is enabled for main-branch `push` events (PR #289), not silently skipped on the normal main-push workflow.

Runtime evidence: staging run [42365076271](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/42365076271), 5 passed / 0 failed / 0 skipped, including the admin approval-queue test. This is limited to the three listed queue reads; it does not prove every admin PII-bearing route.

## Combined delivery checkout-group claim authorization — 7 November 2026

`POST /delivery/jobs/checkout/{checkoutGroupId}/claim` resolves the delivery profile from the authenticated user and requires the caller-supplied agent ID to match that profile before locking or mutating seller orders. `DeliveryService.claimCheckoutGroup` locks all orders in the checkout group and requires every seller order to be ready, unassigned and eligible for delivery before assigning the group.

New `DeliveryServiceTest` coverage verifies spoofed agent ID rejection before JDBC/order access, successful all-order assignment with shared OTP/single payout snapshot, and no mutation when one seller order is not ready. This is service-level mocked coverage only; the distinct-agent Oracle lock race remains unverified.


## Public endpoint abuse-control evidence update — 7 November 2026

Source review of SellerOnboardingLeadController and SearchAnalyticsController confirms persistent Oracle-backed rate-limit calls execute before service persistence. The shared limiter hashes scope and identifier before storing a bucket, so raw email, phone, lead ID, IP or user ID is not stored in API_RATE_LIMIT_BUCKETS.

This PR adds explicit negative-path controller tests:
- Seller lead creation budget rejection stops before SellerOnboardingLeadService.start and before the independent email/phone budgets are evaluated.
- Seller OTP-send budget rejection stops before the lead service is invoked.
- Search analytics budget rejection stops before SearchTrendRepository.save.

These tests prove controller ordering with mocked limiter/repository dependencies; the Oracle limiter's independent-session contention and actual reverse-proxy remote-address behavior remain separate runtime questions. This update does not close P1-D.


## Bargaining chat read/list ownership evidence — 7 November 2026

The service scopes buyer chat listing by normalized authenticated buyer email and seller chat listing by the approved seller profile resolved from the authenticated account. Notification listing is scoped by normalized recipient email and active role; marking a notification read uses the notification ID together with recipient email and role.

The follow-up regression slice adds query-boundary tests for:
- Buyer chat listing uses only the authenticated buyer email.
- Seller chat listing uses only the approved store resolved from the authenticated seller email.
- Notification listing uses the authenticated recipient and active role.

Existing tests already cover cross-buyer and cross-store denial for message sends and offer responses, plus recipient-scoped notification read updates. These remain mocked JDBC/service tests: they do not prove Oracle execution plans, row-level database policies, or full authenticated browser journeys. The broader IDOR matrix remains open.


## Active-role checks at seller, delivery and tracking boundaries — 11 November 2026

Source review found that record ownership alone allowed a valid multi-profile account's BUYER-scoped token to call seller or delivery operations for another profile the same account owned. Tracking also authorized solely by identity/profile ownership, allowing a non-BUYER session to reach buyer order tracking and the buyer delivery OTP branch.

Seller operations and seller document upload/list now require SELLER role; delivery job operations and location updates require DELIVERY role. Tracking reads require BUYER for buyer-owned orders or DELIVERY for assigned rider orders, and only BUYER receives the delivery OTP. Existing record-owner, active-profile and order-state checks remain in force. New deterministic regressions cover cross-role denial and valid delivery/seller role paths.

**Evidence boundary:** exact-head CI and Oracle runtime checks are pending. Tests use mocked services/repositories; no data was accessed or mutated.


## 14 November 2026 — seller lead pre-verification integrity

The public seller-lead start endpoint may locate an existing lead by email/phone so the applicant can continue its OTP challenge. Re-submitting the same contact pair must not mutate the stored applicant name before contact ownership is verified. The implementation now returns the existing lead reference without updating applicant fields; a service regression test asserts that neither an UPDATE nor a duplicate INSERT occurs on this path. This narrows the unauthenticated mutation surface but does **not** close the separate public lead-enumeration/anti-bot review or replace OTP verification.


## 14 November 2026 — seller lead response normalization

The public lead-start endpoint now returns the same `STARTED` status for both newly created and resumed leads. This removes the explicit `EXISTING` response signal while preserving the lead ID required by the current OTP-resume API. A service regression test covers the resumed-lead path and continues to assert that applicant identity fields are not updated before contact verification.

**Residual risk:** the stable lead ID is still returned for a matching email/phone pair, and lead-specific OTP endpoints remain addressable by that ID. This bounded response normalization does not close lead enumeration or replace contact verification. A stronger opaque, short-lived challenge design would require an API/schema/UI migration and separate review.


## 14 November 2026 — seller lead state-transition hardening

Contact OTP verification is now limited to leads in the `STARTED` state and uses a conditional database update so concurrent or replayed requests cannot move an advanced lead back to `CONTACT_VERIFIED`. Callback requests are limited to `CONTACT_VERIFIED` and likewise use a conditional update. Conflicting or stale transitions return HTTP 409. Regression tests cover invalid/replayed state transitions.

This does not replace Oracle-backed concurrency testing; the conditional update is designed to make the database the final arbiter under concurrent requests.


## 17 November 2026 — Daily Help booking identity source

The authenticated buyer's session is now authoritative for the persisted Daily Help booking name and phone. The request remains the source only for service selection, selected slot, requested duration, and the service address/locality chosen for that booking. The controller rejects a phone that does not match the authenticated account and does not persist a client-supplied display name. Regression tests cover spoofed-name replacement and blank account-name rejection. This is a narrow hardening item, not a complete endpoint/IDOR certification; all other open route-owner gaps remain open.


## 20 November 2026 — consolidated web security controls

The following cross-cutting controls are now implemented on the web-only security branch:

- Browser authentication uses the same-origin `/api/v1` route through Vercel and Vite. All standalone portals install the shared secure-fetch transport. Session cookies are HttpOnly, Secure and host-only; unsafe browser requests require the double-submit CSRF cookie/header pair. Browser-readable session tokens are replaced by a non-secret marker after migration.
- Session credentials are stored as SHA-256 digests in Oracle. V46 adds immutable absolute expiry, a 30-minute sliding idle expiry and atomic opaque-token rotation. The browser refreshes at 15-minute active intervals; the database compare-and-update rejects concurrent/replayed refresh attempts. Absolute lifetime remains 12 hours.
- OTP send is limited to 5/hour per identifier and 10/hour per pseudonymous device; verification is limited to 20/hour per identifier and 30/hour per device. The device value is untrusted friction only; the stored bucket key is hashed.
- Trusted client-IP resolution ignores forwarded headers unless the immediate peer matches an explicitly configured trusted proxy CIDR. IP-derived OTP buckets are intentionally inactive until `KU_SECURITY_TRUSTED_PROXY_CIDRS` is populated with the verified Vercel/Render ingress chain. Do not infer or guess those CIDRs.
- Admin routes retain the existing `ROLE_ADMIN` gate and now require a separate TOTP step-up for all non-MFA admin routes. TOTP secrets are AES-GCM encrypted; recovery codes are one-time hashes; step-up is bound to the active session and expires after 10 minutes. TOTP replay is rejected.
- Admin mutations are written to append-only `SECURITY_AUDIT_EVENTS` (V44), with redacted handler metadata and failure logs. Seller and delivery-fleet admin responses use explicit DTOs rather than returning the JPA entities.

### Still not certified / release gates

- The route-family inventory above is not a complete endpoint-by-endpoint IDOR certification. Remaining work is to enumerate every identifier-bearing read and mutation, add positive/negative owner/role tests for every endpoint, and add DB-backed owner-isolation tests where repository query behavior is part of the boundary. The existing tests are a subset and many are mocked service/controller tests.
- Explicit DTO conversion is currently limited to admin seller and delivery-fleet responses. Continue the response-contract inventory across buyer, seller, delivery, Daily Help, bargaining, tracking and admin.
- Admin audit currently covers mutations, not all sensitive reads, authentication/session events or authorization denials. External alert routing, retention and access review are not configured.
- CSP remains report-only pending actual browser reports and a verified asset inventory. Authenticated DAST has not been run.
- V43–V46 Oracle migrations have not been applied to staging in this branch. Do not merge/deploy before isolated staging migration rehearsal, backup/rollback checks, refresh concurrency checks, admin MFA recovery rehearsal and full web role journeys.

**Evidence boundary:** source and automated test changes only. No staging/production Oracle migration, production secret/config change or deployment is claimed by this section.



---

## Source: `PHASE-0-EXECUTION-STATUS.md`

# Phase 0 — Current Execution Status

**As of:** 2026-11-06  
**Repository:** `imgupta/kuraliupdates-bazaar`  
**Current main commit:** `fa5047342889e7940991cb1cb65d9482df3cd941`  
**Status:** OPEN — substantial progress, not certified complete.

## Executive summary

The critical Oracle V30 startup blocker has been resolved through application code and deployment. The corrected V30 migration ran successfully against the configured Oracle 23 database. Flyway repaired the single failed V30 history entry, validated 31 migrations, reapplied V30, and Render marked the deployment live.

Phase 0 is still open because security authorization coverage, transaction/write ownership mapping, async/process-local state, frontend integration/storage inventory, and full staging workflow evidence are incomplete. Production India-only residency and secret rotation remain release gates.

## Verified completed items

| Area | Evidence | Status |
|---|---|---|
| Oracle connectivity | Render startup log shows successful Hikari Oracle connection to Oracle 23 | Passed |
| Failed V30 history recovery | Flyway logged successful schema-history repair, restricted to the known failed V30 | Passed |
| Migration validation | Flyway validated 31 migrations | Passed |
| V30 application | Flyway logged successful application; schema at v30 | Passed |
| Render deployment | Deployment `dep-dbmpnrfavr4c73917b6g`, commit `fa5047342889e7940991cb1cb65d9482df3cd941`, status live | Passed |
| Backend verification | PR #230 Spring Boot verification | Passed |
| Frontend verification | PR #230 frontend lint and production build | Passed |
| Phase 0 smoke-runner unit tests | `tests/productionSmoke.test.mjs` is included in frontend CI and passed in the latest observed frontend job | Passed |

## Current application and deployment design

- Render service `kuraliupdates-bazaar` deploys from `main`; Singapore is accepted for development/staging only.
- `GET /api/v1/health` remains the database-backed readiness check.
- `GET /api/v1/health/live` is process liveness only and must not claim Oracle health.
- The source audit hardens unknown routes to authenticated-by-default. Existing broad `/buyers/**`, `/sellers/**`, and `/delivery/**` permit rules remain for compatibility and require endpoint-by-endpoint review; they are not considered closed.
- The PR #228 branch is stale relative to the current main commit (49 commits ahead, 1 behind and diverged). Its old V30 diff must not overwrite the corrected V30 migration. This follow-up branch is based on current main and carries forward only the relevant liveness, smoke, security-default and diagnostics-query changes.

## Open Phase 0 work

### 1. Security and authorization — OPEN / HIGH PRIORITY
- Complete the endpoint matrix for every MVC, WebSocket and non-MVC route: public intent, authentication, role, record ownership, state transition and PII returned.
- Review broad public route prefixes and narrow them only after explicit public onboarding/catalogue paths are enumerated.
- Add/run negative tests for anonymous, malformed/invalid, expired/revoked session, wrong role, wrong owner, IDOR, OTP replay/attempt limits, duplicate/race and suspended accounts.
- Review seller onboarding public endpoints for enumeration, lead-ID entropy, throttling, OTP expiry/replay and callback-consent handling.
- Review admin DTOs for overexposure of seller, buyer and delivery-agent PII; replace entity serialization with minimized response DTOs where needed.

### 2. Transactions and persistence ownership — OPEN
- Inventory all repository writes, JdbcTemplate, EntityManager, native SQL and direct entity mutation with callers and table ownership.
- Map transaction propagation, isolation, rollback rules, locking, idempotency and cross-domain writes.
- Review Order, Seller, Delivery, Auth, Daily Help, Negotiation, OTP and Seller Onboarding service boundaries.
- Replace or durably coordinate process-local OTP resend throttles and any in-memory workflow state before multi-instance operation.
- Test rollback/partial failure, duplicate requests, concurrent checkout/claim/complete, and retry behavior.

### 3. Async, integration and operational behavior — OPEN
- Enumerate scheduled jobs, async executors, application events, WebSocket handlers, polling, cache and process-local state.
- For each external provider, record data processed, region/subprocessor, credentials, timeout, retry/backoff, idempotency, webhook verification, retention and deletion.
- Review log redaction, audit trail, secret injection/rotation and file/document scanning failure modes.

### 4. Frontend and browser behavior — OPEN
- Complete portal route → component → API call mapping, auth bootstrap/session refresh, browser storage key inventory and PII/token persistence review.
- Verify deep-link, refresh, SSO handoff, cross-portal redirects, polling and subscription cleanup.
- Re-run browser smoke against the now-live staging API. A successful API liveness/anonymous guard smoke is not equivalent to full authenticated buyer/seller/delivery/provider/admin lifecycle E2E.

### 5. Database, recovery and data safety — PARTIALLY COMPLETE
- V30 failed-history recovery and reapplication are complete; Flyway validated 31 migrations at startup.
- Still reconcile migration source provenance for V1–V13 and review the full DDL/data transformation history.
- Capture and retain a sanitized post-recovery diagnostic report including V30 history metadata and AUTH_OTPS check constraint definition, if available through the approved diagnostics path.
- Validate backup/restore and recovery ownership; do not infer backup recoverability from a successful migration.
- Verify critical constraints/indexes and profile-link backfill assumptions before production migration.

### 6. Residency, secrets and compliance — OPEN RELEASE GATES
- Produce resource-by-resource India-only production data-flow/residency evidence for database, backups, logs, documents, CDN, email/SMS, telemetry and support access.
- Rotate/revoke exposed or legacy secrets, invalidate affected sessions/tokens and verify production environment injection. This remains deferred, not remediated.
- Obtain qualified review of seller/provider contracts, payment/fund flows, GST/tax, food/business licences and Punjab labour/gig-worker applicability.

## CI and PR disposition

- PR #230 is merged; its Oracle recovery deployment is live.
- PR #228 has been closed as superseded. It diverged from main and contained a stale V30 migration diff.
- The old PR #228 CI has successful backend/frontend checks. Its previous smoke failure was caused by the then-unavailable staging API. The failed smoke job has been rerun after the Oracle recovery deployment; result is pending at the time of this status snapshot.
- This branch carries forward the source-only liveness/smoke improvements and the default-deny fallback. The next CI run must pass before merge.
- No authenticated transactional E2E is claimed: the current PR/push workflow deliberately disables transactional flows unless a trusted scheduled/manual run explicitly enables them with synthetic fixtures and cleanup.

## Phase 0 exit decision

**Phase 0 is NOT COMPLETE.** The Oracle V30 deployment blocker is resolved, but the source/security/transaction inventories and negative tests are not complete, and production residency/secret/compliance gates remain open.

Do not authorize FE-1/BE-1 package extraction or broad service decomposition until the open engineering inventories and high-risk authorization tests have evidence, owners and disposition.

## Security allowlist refinement — 2026-11-06

A second source review found that the earlier authenticated-by-default change still retained broad `/buyers/**`, `/sellers/**` and `/delivery/**` permit rules. It also would have blocked public OTP login/registration and assisted seller lead onboarding because those routes sit outside the broad prefixes. The allowlist has now been narrowed to explicit method/path pairs.

Public routes explicitly retained:
- GET health and OpenAPI/Swagger documentation.
- POST `/auth/send-otp`, `/auth/registration-check`, `/auth/verify-otp`, and `/auth/portal-handoff/redeem`.
- GET buyer product search, Daily Help service/availability discovery, and registration OTP settings.
- POST seller lead creation/contact OTP/callback, delivery registration, legacy seller registration (410 response), and search analytics.
- `/e2e/**` only because each staging E2E controller separately validates strong custom shared-token headers, staging environment, and allowlisted synthetic identities where applicable.
- Admin routes require `ROLE_ADMIN`; all other routes require an authenticated session.

Added `SecurityConfigTest` to exercise public login/onboarding/discovery routes, authenticated-by-default buyer/seller/delivery/unknown paths, admin rejection for a BUYER role, valid bearer-session access and invalid-session rejection. Added `SessionAuthenticationFilterTest` for role authority construction and missing/invalid bearer behavior.

Residual risks remain: public seller lead and search analytics endpoints need abuse/rate-limit review; E2E route custom-token behavior needs staging-only verification; method-level ownership/IDOR tests remain incomplete. The explicit allowlist reduces accidental anonymous exposure but does not close the complete security audit.


## Latest verification addendum — 2026-11-06

- PR #228 is closed as superseded by PR #231. The old branch is not to be merged.
- PR #231 is based on current main and remains a draft. Current head at this snapshot: `373c646f2587e3c29b913d413f755e8bf0ac7ed3`.
- Latest backend verification and frontend lint/build checks passed for the current head, including the explicit seller service-area public-route matcher and test.
- The Phase 0 staging smoke run against the shared staging API passed: `GET /api/v1/health` returned HTTP 200 in 379 ms; the report recorded `databaseHealthChecked=true`; six anonymous buyer/seller/delivery/Daily Help access probes returned HTTP 401; total 7 passed, 0 failed.
- The browser run on the same smoke/security code passed 3 public portal/login-entry checks. Nine authenticated or transactional tests were skipped; no claim of full buyer/seller/delivery/provider/admin lifecycle E2E is made.
- The latest follow-up commit additionally fixes search analytics attribution: client-supplied `userId` is ignored; only a verified `UserEntity` principal can be associated with a search. Tests cover anonymous spoofing and authenticated attribution.
- The current latest-head E2E workflow run is queued behind an older Playwright Chromium-install job. The smoke and browser suite evidence above is from the immediately preceding code head, which contains the same smoke/security changes; the latest change is isolated to analytics attribution and its unit tests.

### Newly recorded source-level risks

- `AuthController` keeps one-time portal handoff codes in a process-local `ConcurrentHashMap` with a 60-second TTL. Codes are lost on restart and are not shared across multiple application instances; replace with a durable, atomic, one-time store before horizontal scaling.
- Public seller-lead onboarding and public search analytics still need abuse/rate-limit controls and enumeration review.
- Search analytics no longer trusts request-body user IDs, but query retention, privacy minimization and abuse throttling remain open.


## Latest head update — 2026-11-06

- Current PR #231 head is `373c646f2587e3c29b913d413f755e8bf0ac7ed3`; backend verification and frontend lint/production build passed.
- The public-route allowlist explicitly includes GET `/seller-service-area` because seller onboarding/checkout needs the configured service-radius view. Its PUT counterpart remains protected by the admin route policy.
- The search analytics endpoint now ignores any user ID supplied in the request body and attributes a search only from the authenticated session principal. Tests cover both anonymous spoofing and authenticated attribution.
- The latest E2E workflow run is queued behind an earlier Playwright job still waiting at Chromium installation. The previously completed staging smoke/browser run remains the latest completed staging evidence; it verified /health HTTP 200 and all 7 read-only checks, with 3 public browser checks passing and 9 authenticated/transactional checks skipped.


## Current continuation — 2026-11-06

- Added durable portal handoff implementation on the Phase 0 branch: V31 creates AUTH_PORTAL_HANDOFFS; only the SHA-256 digest of a 256-bit random code is stored; redemption uses an atomic conditional update in a separate REQUIRES_NEW transaction. This removes process-local state and makes handoff work across restarts/instances. V31 is pending CI and staging migration validation; it is not yet deployed.
- Added a delivery tracking authorization fix: a session can update live location only when its matching delivery profile is in ACTIVE status. Regression coverage includes pending-profile rejection.
- Added CORS support and a preflight regression test for X-Active-Role and X-E2E-Run-Id, which are used by negotiation and run-scoped test flows.
- Added a detailed endpoint authorization/state inventory in docs/PHASE-0-ENDPOINT-AUTHORIZATION-MATRIX.md.
- Latest head at this checkpoint: 8ab9236a518f55439e487304abff3050fbe640d6. CI is running; the previous portal handoff compile failure (missing shared TTL constant) was corrected in the subsequent head.


## Latest continuation verification — 2026-11-06

- Current source head for this snapshot: ddfaaceef90f482b2aba05c5e0fc3b01241b14b2. Backend Maven verification and frontend lint/production build passed. Full backend test job and frontend regression/build job also passed on this head.
- The latest E2E/read-only smoke workflow is still installing Chromium; smoke and browser tests have not run for this head yet.
- The portal handoff code is now persisted in AUTH_PORTAL_HANDOFFS via V31. The redeemable value is a 256-bit random code; only its SHA-256 digest is stored. The consume operation is a conditional update and commits in a REQUIRES_NEW transaction before session and role revalidation. V31 is not yet deployed or applied to Oracle.
- Delivery live-location writes now require the associated delivery profile to be ACTIVE and owned by the session user.
- CORS now permits X-Active-Role and X-E2E-Run-Id. The preflight regression test checks these headers; test casing was aligned with Spring's lowercase response formatting.
- Earlier test-only failures (missing shared TTL constant, CORS assertion case, Long-vs-Integer comparison and unnecessary Mockito stubbing) were corrected. The latest quality and backend test runs pass.
- The latest shared staging smoke result still refers to main before V31: /health returned HTTP 200 and all seven read-only checks passed. It is not evidence that V31 has migrated or deployed.


## Admin audit identity refinement — 2026-11-06

Seller onboarding lead updates/notes and registration OTP policy changes now record the authenticated administrator's stable userId as the audit actor. The controllers fail closed if an authenticated UserEntity principal is unavailable. This change is on the latest branch head and awaits CI.


## Transaction/write-path inventory — 2026-11-06

Added docs/PHASE-0-TRANSACTION-WRITE-INVENTORY.md. Static source review found transaction boundaries on the main grocery order, delivery claim, Daily Help, bargaining, seller inventory, address, OTP, onboarding, draft and cleanup write paths. Important remaining concurrency proofs include Oracle stock depletion and multi-seller rollback, two-rider claim races, Daily Help slot races, bargain acceptance idempotency, OTP resend cooldown races and address default consistency. V31 portal handoff atomic consume remains pending Oracle staging validation.


## Latest head status — 2026-11-06

- Current branch head: b98a4bae16043405b932c2bd58a55dc679807b5d.
- Spring Boot/Maven verification passed on this head.
- Frontend lint and production build passed on this head.
- Full backend and frontend regression checks passed on the preceding code head; the intervening changes are audit actor identity and documentation. The latest quality workflow has rerun on b98 and passed.
- The latest CI/E2E workflow is pending behind an older run that is still in Playwright Chromium installation. Read-only smoke and browser E2E have not completed on the latest head.
- V31 portal handoff persistence is compiled and unit-tested, but not yet deployed or applied to Oracle. Do not merge until staging applies V31 and readiness plus handoff checks pass.


## 14 November 2026 — Admin CRM and order-operations implementation checkpoint (PR #357)

PR [#357](https://github.com/imgupta/kuraliupdates-bazaar/pull/357) was merged to `main` as `11556e423a7c0128848ccd4788f2da372fb6ee94` (source head `b82a1d1073da08f268c7c4d3677c376544c2b608`). The change adds customer search/edit support to the admin CRM journey and an admin Orders workspace, including controlled pre-fulfilment item quantity changes with inventory locking/recalculation, order event history, admin-only internal notes, refund request/reconciliation records, and a durable customer-notice outbox.

Exact-head CI evidence: workflow run `43588014410` passed frontend checks/build, backend focused regressions and full backend verification, read-only API smoke and browser E2E jobs. The E2E job's configured tests passed; this is not evidence of an Oracle migration run or a transactional lifecycle against isolated Oracle. Docker security gate `43588014452` passed the final image/build-context check excluding Oracle wallet and CI fixtures. SonarCloud was skipped.

**Phase 0 disposition is unchanged: NOT COMPLETE / formal exit OPEN.** PR #357 is a delivered application feature slice, not closure evidence for exhaustive endpoint ownership, all table writers/transactions, Oracle schema/migration/restore verification, production India residency, credential rotation/history remediation, or qualified Indian legal/tax/payment/labour review. Migration V39 was added by the PR but its execution against staging Oracle is not verified here. See the formal evidence register for the closure pack.



---

## Source: `PHASE-0-FORMAL-EVIDENCE-REGISTER.md`

# Phase 0 — Formal Evidence and Exit Register

**Prepared:** 6 November 2026  
**Repository baseline:** `main` at `4dc3a9219c6f55a869d468c0d33b79ec19f7bced` (PR #264 merged)  
**Purpose:** Reconcile Phase 0 work, evidence and exit formalities without converting missing evidence into a pass.  
**Decision:** **Formal closure is not evidenced by the current repository record.** The completed security-hardening milestone is acknowledged; the exit register remains open until the blocking evidence below is attached and independently reviewed.

## 1. What is confirmed complete

| Work item | Evidence | Disposition |
|---|---|---|
| Default-deny route policy, explicit public method/path allowlist and ADMIN route restriction | PR #231 merged; source changes and security regressions | Implemented and merged |
| Persistent one-time portal handoff storage | PR #231 / Flyway V31 source and tests | Implemented; Oracle deployment/runtime evidence must be separately retained |
| Delivery live-location ownership guard | PR #231 | Implemented and merged |
| CORS active-role / E2E run-id preflight coverage | PR #231 | Implemented and merged |
| Search analytics attribution from verified session, not caller userId | PR #231 and later Phase 1 regression coverage | Implemented and tested at stated PR scope |
| Daily Help profile mutation controller guard coverage | PR #253 | Merged; CI passed |
| Isolated H2 OTP-attempt JDBC transaction tests | PR #253 | Merged; local H2 evidence only, not Oracle proof |
| Buyer address controller session/ownership tests | PR #255 | Merged; CI passed |
| Buyer order history, tracking and pickup controller authorization tests | PR #257 | Merged; exact-head CI passed |
| Delivery controller authenticated-principal guard tests | PR #258 | Merged; 204 Maven tests passed, frontend checks passed, read-only smoke 7/0 with databaseHealthChecked=false; browser E2E 3 passed / 9 skipped |
| Buyer checkout/order-history BUYER-role enforcement at controller and service boundaries | PR #259 | Merged; 215 Maven tests passed; frontend and seller-registration quality gates passed; smoke 7/0 with databaseHealthChecked=false; browser E2E 3 passed / 9 skipped |
| Seller controller bearer-session forwarding across seller portal routes | PR #262 | Merged; 223 Maven tests passed; frontend and seller-registration quality gates passed; smoke 7/0 with databaseHealthChecked=false; browser E2E 3 passed / 9 skipped |

**Important boundary:** PRs #253, #255, #257, #258, #259 and #262 are subsequent Phase 1 authorization/test slices. They improve the evidence base but do not retroactively prove that every Phase 0 exit criterion has been met.

## 2. Formal exit checklist

Use only these dispositions: **PASS — evidence attached**, **PARTIAL — bounded evidence**, **BLOCKED — prerequisite absent**, or **NOT VERIFIED — no authoritative evidence found**.

| Exit criterion | Current disposition | Evidence / missing proof |
|---|---|---|
| Every HTTP endpoint mapped to method, path, public/authenticated role and resource owner | PARTIAL | Endpoint authorization inventory exists; exhaustive method-level matrix and proof for every sensitive route not demonstrated |
| Every sensitive endpoint has anonymous, wrong-role, wrong-owner and correct-owner tests | PARTIAL | PR #231 and Phase 1 PRs #253/#255/#257/#258/#259/#262 cover specific slices; full seller, delivery, Daily Help, negotiation, admin and nested-resource matrix remains open |
| Every repository/entity/table/native SQL writer has a domain owner and call path | PARTIAL | Transaction/write inventory exists; current-state doc says full call graph and all writers remain incomplete |
| All transaction boundaries, propagation, isolation, rollback rules and cross-domain participants inventoried | PARTIAL | Known transaction observations recorded; exhaustive proof and failure/rollback tests remain open |
| All Flyway migrations and DDL mapped, applied versions/FKs/triggers verified against live Oracle | PARTIAL | Render logs confirm V43–V46 applied to schema ADMIN (v46); full migration/DDL/constraint/trigger inventory and backup/restore evidence remain outstanding |
| Scheduled jobs, async executors, event listeners, WebSocket handlers and process-local state fully inventoried | PARTIAL | Earlier source scan found no scheduled/async/event listener in inspected paths; full repository-wide inventory and WebSocket/non-MVC confirmation required |
| External integrations, secrets, timeouts, retries, idempotency, webhooks and failure behavior inventoried | PARTIAL | Preliminary register exists; full integration inventory and verified secret lifecycle absent |
| Critical workflows traced across happy path, auth, retries, timeouts, duplicates and partial failure | PARTIAL | Workflow and transaction inventories exist; complete end-to-end evidence remains incomplete |
| Frontend route/build/import/context/auth-storage/refresh dependencies fully mapped | PARTIAL | Route and architecture inventories exist; current-state document still lists full frontend context/import/auth-storage mapping as remaining |
| Hosting, database, replicas, object storage, backups, logs, CDN, vendors, support access and DR regions verified | BLOCKED | Render backend region was observed as Singapore on 3 Nov 2026; Oracle and several other regions/vendor flows remain unverified. India is production target, not verified current residency |
| Data inventory, purposes/notices, lawful basis, processors, retention/deletion, backups and rights workflows evidenced | PARTIAL | Preliminary legal/data register exists; complete operational implementation and processor/retention evidence absent |
| Backup/restore and migration recovery rehearsal completed | NOT VERIFIED | No successful restore/recovery rehearsal evidence attached |
| Credential/wallet exposure containment, rotation and secret-only runtime validation complete | BLOCKED | PR #84 remains explicitly draft and says do not merge/deploy until replacement wallet/secret files and environment values are securely configured and validated. Treat historical committed material as potentially exposed; do not print secrets |
| Qualified Indian legal/tax/company/labour/payment professional review completed | BLOCKED | Legal register explicitly says preliminary issue spotting, not legal sign-off; counsel/CA/CS/bank/provider confirmation remains required |
| All Critical/High findings have verified containment, owner, due date and regression evidence | PARTIAL / BLOCKED | PR #84 is an explicit release blocker; hosting, legal, backup and full authorization items lack complete closure evidence |

## 3. Evidence register — links and source records

- PR #231 — Phase 0 security-hardening milestone: https://github.com/imgupta/kuraliupdates-bazaar/pull/231
- PR #253 — Daily Help profile guards and H2 OTP test isolation: https://github.com/imgupta/kuraliupdates-bazaar/pull/253
- PR #255 — buyer address ownership/session tests: https://github.com/imgupta/kuraliupdates-bazaar/pull/255
- PR #257 — buyer order history/tracking/pickup controller tests: https://github.com/imgupta/kuraliupdates-bazaar/pull/257
- PR #258 — delivery controller principal guards: https://github.com/imgupta/kuraliupdates-bazaar/pull/258
- PR #259 — buyer checkout/order-history role enforcement: https://github.com/imgupta/kuraliupdates-bazaar/pull/259
- PR #262 — seller controller bearer-session boundaries: https://github.com/imgupta/kuraliupdates-bazaar/pull/262
- PR #84 — Oracle wallet/secret remediation gate: https://github.com/imgupta/kuraliupdates-bazaar/pull/84
- Canonical source inventory: `PHASE-0-ENDPOINT-AUTHORIZATION-MATRIX.md`, `PHASE-0-TRANSACTION-WRITE-INVENTORY.md`, `SERVICE-DEPENDENCY-MAP.md`, `DATA-OWNERSHIP-MATRIX.md`, `INDIA-LEGAL-REGULATORY-AND-SECURITY-REGISTER.md`, `CURRENT-STATE.md`.

CI results are scoped to the exact PR heads and test suites described in each PR. A green workflow does not imply skipped authenticated E2E, Oracle concurrency, live database readiness, restore, residency or legal sign-off passed.

## 4. Required closure evidence pack

Attach these artifacts before changing the final disposition to closed:

1. Exhaustive endpoint-method-role-owner matrix, with a test reference for every sensitive route and explicit disposition for routes with no owner check.
2. Repository/table/native SQL writer and transaction-boundary inventory reconciled to the current source SHA.
3. Complete migration ledger plus authorized read-only Oracle evidence for applied versions and schema objects.
4. Isolated Oracle integration test report for critical concurrency/rollback/idempotency cases, or an approved documented exception that keeps the relevant launch gate blocked.
5. Successful backup restore and migration recovery rehearsal report, including environment, timestamp, source/target, checksums/validation and approver; never include credentials.
6. Provider evidence for compute, database, replicas, documents, backups, logs, CDN/cache, email/SMS, support and DR locations, with India production target assessed.
7. Secret incident/rotation record confirming replacement wallet and credentials are configured through protected secret storage, old credentials invalidated, and runtime validated without exposing values. Coordinate Git-history purge only after rotation and approved process.
8. Qualified Indian counsel, CA/CS, labour, insurance and bank/payment-provider review against the actual entity, contracts, fund flow and worker operations. Record reviewer role, date, scope and written outcome; this repository checklist is not that review.
9. Critical/High risk register with containment, accountable owner, due date, regression evidence and explicit risk acceptance where applicable.
10. Final reviewer sign-off tying all above artifacts to one immutable source commit and the exact environment/runtime evidence.

## 5. Sign-off form

| Field | Required entry |
|---|---|
| Source commit reviewed | Exact immutable SHA |
| Technical owner | Name / role / date |
| Security reviewer | Name / role / date |
| Data/hosting reviewer | Name / role / date |
| Legal reviewer | Qualified professional / firm / scope / date |
| Finance/tax/payment reviewer | Qualified professional/provider / scope / date |
| Backup/restore approver | Name / role / date / evidence reference |
| Critical/High risks accepted | IDs, owner, rationale, expiry |
| Final decision | OPEN / CLOSED WITH APPROVED EXCEPTIONS |
| Approval evidence | PR/review references and artifact links |

No reviewer identity, approval, legal opinion, restore result, region or secret rotation is inferred or pre-filled.

## 6. Relationship to Phase 1

Phase 1 continues independently as functional/security validation. Current Phase 1 merged authorization slices include PRs #232–#264 as recorded in `PHASE-1-EXECUTION-PLAN.md`. Remaining work includes the broader IDOR matrix, authenticated role journeys with isolated identities/OTP/cleanup, Oracle-backed concurrency and rollback, abuse/privacy controls, and operational recovery proof. Phase 1 test progress must not be used to declare Phase 0 legal, residency, backup or secret-management gates complete.

**Formal disposition as of 6 November 2026: Phase 0 milestone delivered; formal exit not evidenced. Keep Phase 0 closure and production release gates open until the closure evidence pack is complete and approved.**


## 14 November 2026 — PR #357 admin CRM/order-operations evidence addendum

- PR [#357](https://github.com/imgupta/kuraliupdates-bazaar/pull/357) merged to main as `11556e423a7c0128848ccd4788f2da372fb6ee94`; exact PR head: `b82a1d1073da08f268c7c4d3677c376544c2b608`.
- Added root-admin protected buyer/customer search and edit support in CRM, with prefilled existing customer details, and admin Orders operations for search/detail/contact/delivery updates and eligible unpaid-COD cancellation.
- Added controlled pre-fulfilment item quantity updates with locked inventory adjustment and order total recalculation; append-only order events; private admin-only notes; paid-order refund request/reconciliation ledger; and transactional customer-notice outbox records.
- Exact-head CI: `43588014410` completed successfully. Frontend checks/build, backend focused regression tests, full backend verification suite, read-only API smoke and browser E2E job passed. Docker security gate `43588014452` passed final image/build-context exclusion checks. SonarCloud was skipped. The read-only smoke result is not Oracle readiness; standard PR E2E does not prove transactional Oracle behavior.
- V39 migration source is merged, but no authorized evidence of V39 application to the staging Oracle schema, fresh-schema bootstrap, rollback, backup/restore or Oracle concurrency behavior is attached by this PR.
- Customer notifications are persisted to an outbox; a delivery worker/provider integration is still required for actual email/SMS delivery. Refund endpoints record requests and provider reconciliation references; they do not transfer funds.

**Disposition:** This is additional implementation and CI evidence only. It does not change the formal Phase 0 decision. Phase 0 remains OPEN / NOT COMPLETE until the complete evidence pack in section 4 is reviewed and signed off.



---

## Source: `PHASE-0-TRANSACTION-WRITE-INVENTORY.md`

# Phase 0 — Transaction and write-path inventory

**Audit date:** 2026-11-06  
**Scope:** Static inspection of service-level transaction annotations, repository/JDBC writes, row-lock usage and process-local state. This inventory does not substitute for database concurrency or rollback tests.

## Write-path inventory

| Domain | Transaction boundary observed | Write/consistency behavior | Remaining proof |
|---|---|---|---|
| Authentication/session | AuthService methods use transactions for OTP verification, profile updates, logout/session creation and account checks | Session revocation deletes USER_SESSIONS; account suspension/revocation invalidates existing sessions | Test concurrent logout/redeem and verify account suspension blocks all protected endpoints |
| Buyer addresses | BuyerAddressService has class-level transaction | Clear old default, save selected address and sync legacy USERS address fields in one transaction | Add concurrent set-default test and verify unique/default invariant under two requests |
| OTP | OtpService send/verify are transactional | Persistent hashed cooldown bucket is atomically reserved with Oracle MERGE; OTP hash persistence and consume/attempt updates are grouped | Unit tests cover guard races; Oracle multi-session contention/rollback proof remains open |
| Grocery orders | OrderService placeOrder and multi-seller checkout are transactional | Product rows are locked in deterministic product-ID order; multi-seller checkout wraps seller suborders in one transaction | Add concurrent stock depletion and multi-seller rollback integration tests against Oracle |
| Pickup confirmation | OrderService confirmStorePickup is transactional | Locks the order, validates owner/mode/status/OTP and updates final state | Add replay/concurrent pickup OTP test |
| Delivery claims | DeliveryService claim and combined checkout claim are transactional | Validates authenticated agent ownership/availability and locks order(s) before assigning | Add two-rider same-order race test and combined-checkout all-or-nothing test |
| Delivery tracking | DeliveryTrackingService location update is transactional | Requires DELIVERY-scoped session, matching linked agent profile and ACTIVE delivery approval; order reads are BUYER/DELIVERY role and owner scoped | Add concurrent location write test and ensure old location freshness policy |
| Daily Help | DailyHelpService uses transactions around booking, slot, job and lifecycle operations | Booking and slot updates are persisted through service methods; professional booking/lifecycle ownership is checked before writes | Add concurrent slot booking test, duplicate acceptance test and start/complete replay tests; add Oracle row-owner/concurrency evidence. Unit regression now rejects cancellation of another professional's slot before save |
| Bargaining | NegotiationChatService methods are transactional | Send/offer paths lock chat lifecycle rows with SELECT ... FOR UPDATE; participant ownership is checked | Add concurrent accept/counter/reject tests and verify cart insertion exactly once |
| Seller inventory/orders | SellerService uses transactions around product, availability, order-status and discount changes | Requires SELLER-scoped session; ownership is resolved from authenticated seller profile | Add cross-seller product/order IDOR tests and state-transition race tests |
| Seller service radius | SellerServiceAreaService uses transactions for configuration/history changes | Current value and append-only history update together | Add concurrent admin update/audit consistency test |
| Seller onboarding | SellerOnboardingLeadService wraps lead creation, verification, callback, submission and admin updates in transactions; OTP send delegates to transactional OtpService | Lead status and audit rows are written together on transactional methods | Add duplicate lead creation race test, verification replay test and status transition matrix |
| Seller registration draft | SellerRegistrationDraftService uses transactions for get/normalize, save and delete | Draft rows are scoped to authenticated user | Add concurrent draft update test and verify no cross-user overwrite |
| E2E cleanup | E2eRunCleanupService is transactional | Pre-validates all tagged orders/bookings/chats before writes; deletes only synthetic run-tagged rows and restores stock once | Add Oracle integration rollback test using mixed synthetic/non-synthetic references |
| Portal handoff and session role | PortalHandoffService create is transactional; consume is REQUIRES_NEW; AuthService creates a target session transactionally | Stores only SHA-256 digest of a 256-bit code; conditional update makes consume one-time; new session carries the validated target role and cannot outlive the source session | V31 persistence and atomic consume require Oracle staging validation; role binding has mocked service/controller regression tests |

## State inventory

- Production business state is persisted in Oracle through JPA repositories and JdbcTemplate; the current audit found no other production process-local cache suitable for session, order, booking, negotiation or delivery ownership state.
- Portal handoff was the identified production-relevant process-local map and is replaced in this branch by V31-backed storage.
- E2eOtpCaptureService intentionally uses an in-memory ConcurrentHashMap only for explicitly enabled staging OTP capture. It requires E2E_OTP_CAPTURE_ENV=staging, enabled flag and explicit allowlist; it must remain staging-only and is not a production state store. It is also single-instance and will not share captured OTPs across multiple app instances.
- No @Async, @Scheduled or event-listener workflow was identified in the inspected core controller/service write paths. Re-run a full repository-wide scan before introducing background workers or horizontal scaling.

## Phase 0 exit tests still required

1. Oracle concurrency tests for stock reservation, multi-seller rollback, delivery claim races, Daily Help slot reservation and bargain acceptance.
2. Oracle rollback tests for E2E cleanup and admin configuration/audit writes.
3. OTP resend cooldown concurrency enforcement at the database boundary.
4. Address default uniqueness under concurrent writes.
5. Session logout/revocation and portal handoff concurrent redemption.
6. Full IDOR matrix for buyer/seller/delivery/professional/chat/order identifiers.
7. Backup/restore and schema migration rollback/recovery rehearsal.

