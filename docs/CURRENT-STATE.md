# Current implementation status and remaining work

## 1 December 2026 — latest merged implementation checkpoint (PRs #463–#472)

- PR #463 merged: immutable order financial snapshots/components, deterministic calculation/reconciliation, frozen commercial terms and immutability guards (Flyway V67 source migration).
- PR #467 merged: buyer- and seller-scoped read-only financial-summary APIs and snapshot-backed order financial breakdowns; legacy orders are not reconstructed.
- PR #470 merged: admin seller/order reconciliation, read-only statement preview, idempotent seller-period commercial statement issuance, PDF and outbox status.
- PR #471 merged: financial reporting, proportional commission reversals, unavailable-item refund basis, idempotent invoice credit notes and linked prepaid restoration (Flyway V68 source migration).
- PR #472 merged: seller active-order card now shows products/quantities, total, seller charges, financial breakdown and payment state without collapsible sections; UPI decision actions and COD collection instructions are visible in the same card. No backend/API/database/payment semantics changed.
- Exact-head CI for PR #472 passed backend tests, frontend checks/build, browser E2E/read-only smoke, CodeQL Java and JS/TS, dependency scan, OWASP ZAP, Docker security and source/complexity audits. SonarCloud and private Playwright report publication were skipped.
- Merge SHAs: #463 `fbfbc89ab114f79d0453ec8f7117b210efac07c5`; #467 `a5a39f4d0fe4a170e1564661286e3ea193c39668`; #470 `db1d8ecdcc31cd10d8caa001024cdbd98010f4ed`; #471 `d47745698911a9890100b3b81a730fc6455415b9`; #472 `d248645a5f96978933ae6c0d6507ca30961f359c`.
- **Not verified by merge/CI:** V67/V68 application to staging/production, successful deployment of PR #472, isolated Oracle migration validation, real-device mobile acceptance, email delivery, external refund settlement or production readiness.
- **Financial restrictions remain:** no tax/rate/fee rules activated; buyer platform fee and delivery revenue classification unresolved; seller PDF is a commercial statement, not a GST invoice; email outbox PENDING is not delivery; seller-reported external refunds are not independently verified. Obtain CA/legal approval before enabling statutory tax/fee behavior.
- Next release work: isolated Oracle V67/V68 validation and backup/recovery evidence; verify Render/Vercel deployment by exact SHA; resolve Vercel build-rate-limit; exercise admin seller selection/fee save and seller invoice/refund flows in approved synthetic staging; complete accessibility/device and outstanding ownership/IDOR validation.


## 29 November 2026 — seller portal PRs #450 and #451 merged

- PR [#450](https://github.com/imgupta/kuraliupdates-bazaar/pull/450) delivered the seller workspace redesign and mutation-recovery improvements. Merge commit: `4e2275b83ead897ef614eaa6a4fbedee26e742dd`.
- PR [#451](https://github.com/imgupta/kuraliupdates-bazaar/pull/451) delivered cross-seller negative service tests for payment and return mutations, visible form labels, labelled address-editor dialog semantics, seller-scoped neutral/focus/reduced-motion tokens and updated audit documentation. Merged by squash as `6a2045b201b248dd2ee093cdc1656cfcbd9a773e`.
- Exact-head PR #451 automation passed: backend Maven suite (478 tests), frontend TypeScript/regression/build, browser Playwright E2E, dependency scan, CodeQL Java/JS, OWASP ZAP staging baseline, Docker image fixture exclusion and complexity/source audits.
- PR #451 did not change production backend behavior, API/DTO/schema/migrations, authentication, seller payment/refund semantics, hosting or runtime topology. Seller-direct payment and seller-executed refund boundaries remain unchanged.
- The merge is not evidence of a new production deployment or complete seller journey acceptance. Deployment state on the new merge SHA must be independently checked; no new deployment is claimed here.
- **Accepted residual gaps:** owner-approved merge proceeded without Oracle-backed two-seller integration evidence and without human/device accessibility sign-off. These remain open follow-up work, not completed tests or security sign-off.
- **Seller follow-up backlog:** Oracle-backed two-seller IDOR matrix across products, orders, discounts, documents, payments, complaints, returns and invoices; exhaustive route/controller/service/repository ownership trace including bargaining/chat and onboarding; route aliases/deep links/history/refresh/expired-session behavior; indirect child-row and race-condition review; modal focus containment/restoration; keyboard/screen-reader and WCAG 2.2 AA status-colour contrast review; 320/360/390/768/1024+ px and 200% zoom checks; low-end Android/slow-network profiling; consented seller pilot and owner rollout approval.
- **Broader launch gates remain open:** Phase 0 formal closure; Oracle live-schema and backup/restore evidence; credential/wallet remediation and rotation; India-only production hosting and complete vendor/data-flow verification; qualified Indian legal/tax/labour/payment review; document scanning/retention and seller onboarding acceptance; notification outbox and external refund reconciliation verification.
- Evidence and scope are maintained in [Seller Portal Source Inventory](SELLER-PORTAL-SOURCE-INVENTORY.md), [Seller Experience Implementation Plan](SELLER-EXPERIENCE-IMPLEMENTATION-PLAN.md), [Seller Experience Design System](SELLER-EXPERIENCE-DESIGN-SYSTEM.md), and [Engineering Handoff](CHATGPT-CONTINUATION.md). Do not infer human, Oracle, deployment or production readiness from CI alone.



## 22 November 2026 — PR #382 security release and staging verification

This is the latest evidence checkpoint and supersedes older status statements below wherever they conflict. Full evidence and the overall pending register are in [Security release checkpoint — 22 November 2026](SECURITY-RELEASE-2026-11-22.md).

- PR [#382](https://github.com/imgupta/kuraliupdates-bazaar/pull/382) merged to `main` as `65918519b5a17c51299e80545a77351216a5fdce`.
- Six Vercel web projects (Bazaar, Buyer, Seller, Delivery, Admin, Daily Help) report READY on that exact SHA. The Render backend deployment is LIVE on the same SHA. These provider target labels do not create a separate production environment; the owner-designated environment remains shared staging.
- Render startup logs confirm Flyway successfully applied V43–V46 to Oracle schema `ADMIN`; Flyway reported the schema at v46. This verifies those four migrations only, not a full schema/backup/restore audit.
- Main CI run [#45007469777](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/45007469777) is **FAILED**: frontend checks and backend verification passed, CodeQL Java/JS and dependency scan passed, but browser E2E failed. Four tests passed, two admin authorization checks failed (expected 200, received 403), and six were skipped. Transactional lifecycle E2E was disabled.
- Oracle recovery run [#45007469765](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/45007469765) is **FAILED**: synthetic seller-session issuance timed out after 30 seconds before expired-handoff cleanup/replay and checkout rollback checks ran.
- The main-push ZAP job was skipped. The pre-merge PR baseline recorded 57 PASS, 11 WARN-NEW, zero FAIL-NEW and zero FAIL-INPROG; it was non-blocking and preceded the deployed Vercel edge-header change.
- PR #382 adds same-origin API proxying, HttpOnly browser cookies and CSRF protection, V43 session-token hashing, OTP abuse controls, admin TOTP MFA/step-up, append-only admin mutation audit, browser idle/absolute expiry and token rotation, and security headers/CSP report-only.
- **Release disposition:** staging deployment and V43–V46 application are confirmed; release validation remains open. Admin 403 E2E, Oracle recovery timeout, complete IDOR coverage, trusted proxy verification, authenticated DAST, backup/restore, data-residency and legal/operational sign-off remain outstanding.


## 11 November 2026 — active portal-role enforcement (PR #318 follow-up)

The role-scoped session change in PR #318 is paired with backend enforcement at seller, seller-document, delivery and order-tracking entry points. Seller service calls require an active SELLER session; delivery controller/location operations require DELIVERY; buyer tracking and delivery OTP require BUYER; rider tracking requires DELIVERY plus the existing assignment/profile ownership checks. Regression tests reject cross-portal use even when one account owns multiple profiles. These are source and unit-test findings; exact-head CI and staging/runtime role-switch evidence remain required. No schema, database, credentials or deployment settings are changed.

**Last reconciled:** 7 November 2026  
**Current main evidence checkpoint:** `cf21ae0b5d711c8e472a7a50afb2d4f4155e1ca8` (PRs #285–#289, #294 staging-readiness optimization, #295 seller-contact verification hardening, #296 delivery-tracking ownership hardening, #297 E2E warm-up/read-only parallelization and #299 Daily Help OTP/lifecycle hardening are merged; exact deployed backend SHA is separately verified as `b491795f9b7a7b0d91d21a3835cc6287e190573f`). The detailed source audit below retains its historical baseline `840842662c03ae026c9ddd996b62b074784359a0`; it is not a complete re-audit of every current-main file.

**Phase 0 formal evidence disposition (6 Nov 2026):** The security-hardening milestone and subsequent authorization slices are merged, but the repository still lacks evidence to sign off all formal exit gates. See [Phase 0 Formal Evidence and Exit Register](PHASE-0-FORMAL-EVIDENCE-REGISTER.md) for completed evidence, partial/blocked items, required closure pack and sign-off form. Do not infer backup/restore, Oracle live-schema, India residency, secret rotation or qualified legal review from CI.

This page distinguishes source facts from CI, deployment, database and runtime evidence. See [Engineering Operating Standard](ENGINEERING-OPERATING-STANDARD.md), [Mandatory India PR Governance](INDIA-PR-GOVERNANCE.md) and [Continuation](CHATGPT-CONTINUATION.md).

## Mandatory PR governance

Every PR, including documentation-only, dependencies, configuration and infrastructure, must use the [mandatory PR template and review gates](INDIA-PR-GOVERNANCE.md). It covers Indian central/state/local laws, regulator directions, current vs future-effective vs draft rules, personal/business data lifecycle, hosting and transfers, security, consumer/seller/provider rights, payment and tax impacts, risk ownership, tests and release evidence.

**Production hosting target: India.** This is an approved target, not proof of current region. Read-only Render inspection on 3 Nov 2026 verified the current backend web service region as Singapore. The frontend is a Render static site delivered via CDN and has no single region shown in its service details. Oracle database, replicas, backups, logs, vendor/support access and DR locations remain unverified. This is acceptable for the development/staging environment; no staging migration to India is required. Production remains India-only and requires a provider/architecture decision and resource-level verification before launch. Do not claim India residency from a high-level account setting or provider marketing page.

## Architecture decision

The approved target remains five frontend portals and one Spring Boot JVM containing five enforced backend domain modules: Identity, Marketplace, Orders, Delivery and Daily Help. This is a modular monolith, not five independently deployed microservices. Communications is a shared integration capability.

## Documentation deliverable standard\n\nEvery material code/UI/API/schema/architecture change must update canonical Markdown in the same PR. UI docs must map screen -> route -> component -> exact labels/fields/interactions/states; backend docs must map endpoint -> DTO -> auth/ownership -> service -> repository/table -> transaction -> integration. Keep frontend, backend modular-monolith, API, data/ERD, integration, deployment, security and operations diagrams source-backed. Clearly distinguish implemented, test-verified, runtime-verified, planned and unknown facts. Word/PDF/PPT are generated on demand from current source and canonical docs with commit/date/evidence; see [Codebase Documentation Standard](CODEBASE-DOCUMENTATION-STANDARD.md).\n\n## Phase 0 source audit — partial, not complete

Baseline main SHA: `840842662c03ae026c9ddd996b62b074784359a0`.

### New method-level backend discovery

The source audit inspected all 20 controller files present in the tree. Endpoint families and representative methods are documented in [Backend Service and Dependency Map](SERVICE-DEPENDENCY-MAP.md). The inventory includes auth, buyer, seller, delivery, Daily Help, admin, tracking, negotiation, seller documents, seller onboarding leads/drafts, OTP settings, seller service areas, diagnostics, E2E, search analytics and health.

SecurityConfig source observations:
- `/admin/**` is matched to ADMIN role.
- Selected public paths and final catch-all are `permitAll()`; SessionAuthenticationFilter is inserted in the chain.
- No `@EnableMethodSecurity` was found in the inspected config and no controller `@PreAuthorize` was observed in the inspected files.
- This is not proof of an exploitable authorization defect; endpoint-level filter/service/record-owner behavior must be tested.

High-priority authorization and abuse test candidates:
- Daily Help professional-by-phone and latest-booking-by-phone reads.
- Seller service-area PUT, seller registration OTP admin settings/history.
- Admin onboarding-lead notes/updates, seller document download/scan/verification.
- Delivery location updates and tracking reads.
- Search analytics caller-supplied userId.
- E2E cleanup destructive endpoint and staging-only guard.
- All sensitive APIs against anonymous, expired/revoked session, wrong role, wrong record owner and spoofed active role.

Service coupling/transaction observations:
- OrderService uses Order, Seller and Product repositories plus JdbcTemplate; several transactional methods.
- SellerService uses Seller, Product, Order and BillDiscount repositories; cross-domain Orders coupling.
- DeliveryService uses DeliveryAgent and Order repositories plus JdbcTemplate; in-memory OTP resend cooldown map is resettable/process-local.
- AuthService uses User, UserSession, Seller, DeliveryAgent and DailyHelpProfessional repositories; cross-domain role-profile persistence.
- DailyHelpService uses service/professional/booking/slot repositories; one transaction uses `noRollbackFor=ApiException.class`, requiring failure-semantics review.
- AdminController spans multiple domain repositories and JdbcTemplate.

These are source observations and risk candidates, not proof of runtime exploitability. Full call graph, transaction propagation, all repository reads/writes and negative tests remain incomplete.

### Remaining closure work

1. Enumerate every controller method, HTTP route, authentication requirement, role, record-owner check and negative authorization case; include WebSocket and other non-MVC handlers.
2. Trace each service method to repository/entity/table reads and writes; identify cross-domain persistence access.
3. Inventory all `@Transactional` boundaries, propagation, isolation, nested calls, rollback rules and multi-domain transaction participants.
4. Inventory every JdbcTemplate, EntityManager, native SQL and direct DB access path.
5. Enumerate all Flyway migrations and DDL; map each object to its owning domain. Verify applied versions/FKs/triggers only with authorized read-only database access.
6. Inventory scheduled jobs, async executors, event listeners, WebSocket handlers, caches and process-local state.
7. Inventory all external integrations, secrets/config keys, timeouts, retries, idempotency, webhook validation and failure behavior without exposing credentials.
8. Trace complete workflows (happy path, authorization, invalid input, retry, timeout, duplicate and partial failure): registration/OTP/login; seller lead/onboarding/docs/approval; catalogue/inventory; bargain/cart/checkout; multi-seller order/payment/refund; dispatch/delivery OTP/tracking; Daily Help discovery/booking/start OTP/completion; admin approvals/audit.
9. Complete frontend route/portal import graph, AppContext state/action/effect consumer map, API facade, auth bootstrap/storage, route refresh/deep-link and hosting fallback tests.
10. Build data inventory and flow map: purposes, notices, lawful basis/consent, processors/subprocessors, actual regions, cross-border/support access, retention/deletion, backups, access audit and incident response.
11. Validate legal applicability with qualified Indian professionals for the actual entity, contracts, payment/fund flow, worker model, geography and operational activity.
12. Update source evidence and tests continuously; unknowns remain explicit.

### Phase 0 exit criteria

Phase 0 closes only when every endpoint, table/entity writer, scheduled/async task, integration and critical workflow has an identified owner, dependencies, authz/record ownership, transaction boundary, failure behavior and appropriate test evidence; every migration has an owner and safe rollout plan; data/vendor regions and lifecycle are documented; legal applicability is professionally reviewed; and every Critical/High risk has verified containment, accountable owner and remediation evidence.

Until then, no broad code movement or persistence refactor. Next implementation should be separate, small FE-1 and BE-1 PRs after exit.

## Known release/security blockers and unknowns

- PR #84 wallet/secret handling must not be merged/deployed until secure replacement credentials/configuration are in place and verified. Treat tracked wallet/credentials as potentially exposed; rotate securely. No secrets or wallet contents in source/logs.
- Current Render backend region was verified as Singapore on 3 Nov 2026; frontend is a CDN-served static site without a single region in service details. Oracle DB/replicas/backups and other vendor/data flows remain unknown. India is the production target, not current backend state; provider migration/India-region selection is a pre-production decision.
- Oracle live schema, applied migration versions, FKs/triggers and restore test are not verified here.
- Full endpoint authz/record-owner coverage is incomplete.
- Actual entity incorporation, seller/customer/provider contracts, grievance appointment, GST/FSSAI/payment-provider classification, Punjab/local licences and worker scheme applicability require evidence and professional review.
- Do not run transactional E2E against real/shared data. Use verified isolated synthetic data and safe cleanup.
- No production hosting, credentials, database, payment or deployment changes are included in this governance work.

## Historical implementation notes

Earlier notes and linked domain maps describe observed source state and past CI/deployment runs. Revalidate exact main SHA and current provider status before treating any dated statement as current. CI passing does not prove migration application, live deployment or end-to-end transaction correctness.

## Current consolidated Phase 1 batch — 6 November 2026

A single consolidated branch, phase1/consolidated-security-regression-batch, is being used for the next related P1-A/P1-B/P1-D regression work. It carries the admin seller-lead security-filter test work from PR #265 and adds:
- Daily Help missing/malformed principal coverage across protected controller operations.
- Delivery malformed-principal coverage across every protected delivery operation.
- Delivery tracking HTTP security-filter coverage for anonymous denial and verified bearer-session forwarding.
- Seller-registration OTP settings privacy and ADMIN-only HTTP route coverage, including authenticated audit actor verification.

Existing Daily Help profile ownership, DeliveryService ownership/OTP and SearchAnalytics user-attribution tests were inspected and are retained rather than duplicated. Exact-head CI has not yet verified the new batch. Do not infer runtime database readiness, browser authenticated-flow completion or Oracle transaction correctness from these tests.

### PR #266 first verification cycle

At code head 14dd0167c61aefa5e307b65d7dcfdfe259292264, Seller registration quality gates run 42218558945 passed: full backend Maven **248 tests, zero failures/errors/skips; BUILD SUCCESS**, and frontend TypeScript/production build passed. Focused counts: Daily Help 10, Delivery 5, Delivery Tracking security 3, OTP settings security 3, Admin seller leads security 4. An initial OTP history mock compile error was corrected before this successful run.

Standard KuraliUpdates CI and E2E run 42218558947 is still pending with no jobs reported. This is not a pass. The documentation update requires a new exact-head workflow run before merge.


## Staging cleanup verification finding — 6 November 2026

- PR #268 exact-head workflow run `42232583085` verified all five staging role sessions (Buyer, Seller, Delivery, Provider and Admin), then failed because the run-scoped cleanup endpoint returned HTTP 500. No business transactions or fixture provisioning ran; the workflow explicitly skipped them for the PR event.
- Render application logs at 2026-11-06T14:17:44Z identify the cause: Oracle `ORA-00904: "B"."SLOT_ID": invalid identifier` in `E2eRunCleanupService` during the cleanup preflight count query.
- Source inspection confirms `DAILY_HELP_BOOKINGS` / `DailyHelpBookingEntity` has no `SLOT_ID` field. The authoritative relationship is `DAILY_HELP_PROFESSIONAL_SLOTS.BOOKING_ID` to `DAILY_HELP_BOOKINGS.BOOKING_ID`.
- Fix in branch `phase1/fix-e2e-cleanup-booking-slot-link`: both cleanup preflight relationship checks now use `BOOKING_ID`; the new `E2eRunCleanupServiceTest` asserts the SQL never references `b.SLOT_ID` and verifies the booking/slot relationship in both directions.
- The failed cleanup ran before the service's first write because all ownership checks precede mutations. The five sessions were created with the run tag and have the normal two-hour expiry. The run ID was not printed by the workflow, so no broad/manual cleanup is attempted.
- Exact-head Maven/CI and a fresh staging preflight after the backend fix is deployed are required. PR #268 remains blocked until it passes. Do not infer Phase 1 completion from this fix alone.


## 7 November 2026 — cleanup fix deployed; preflight retest required

- PR #269 merged as `6d9b85b85869d00563b736040fdca6b053e327f7`. Render deployment `dep-dbmu5k6c6qcc73biqedg` is confirmed `live` on the backend service. The fix changes invalid Daily Help cleanup relationship checks to use `BOOKING_ID` and includes a regression test.
- Exact-head PR #269 CI completed successfully: backend suite 263 tests, 0 failures/errors/skips; frontend checks/build passed; read-only staging smoke passed 7/0; browser E2E 3 passed, 11 skipped. The skipped browser tests are not counted as authenticated transaction coverage.
- The earlier PR #268 preflight run `42232583085` remains a failed historical run: five role sessions authenticated, but cleanup returned HTTP 500 from the now-fixed invalid `B.SLOT_ID` reference. It is not a pass.
- The old PR #268 branch is one commit behind main after PR #269. A fresh branch `phase1/staging-preflight-after-cleanup-fix` was created from current main and the safe, non-transactional preflight workflow was reapplied as commit `49a43fe74676c21ac4c20380b9e1d3b3f41dfa7e` to trigger a clean PR event against the deployed fix.
- Next: open/review the fresh PR and verify its exact-head workflow run confirms all five role sessions and exact run-scoped cleanup count. Do not merge until green. Then run the separately trusted transactional staging workflow with owner-approved synthetic fixtures, verify V32/V33 migrations and Oracle-backed cleanup/rollback, and continue remaining authorization/privacy checks. Phase 1 remains IN PROGRESS.


## 7 November 2026 — preflight timeout investigation

- Fresh PR #270 preflight run `42278065698` failed again, but the failure differs from the earlier Oracle SQL defect: the workflow log ends with Node fetch `AbortSignal.timeout` after 20 seconds. No Oracle `B.SLOT_ID` error was observed in this run. No business transactions or fixture mutations were attempted.
- The same exact-head standard CI run `42278065492` is still in progress at this checkpoint; frontend checks passed, backend suite completed successfully, and read-only smoke/browser E2E remained running. Seller registration quality gates `42278065917` passed.
- Render confirms PR #269 backend deployment `dep-dbmu5k6c6qcc73biqedg` is live. Render app logs show the service process restarted around `2026-11-06T19:16:14Z`, but the available log window contains only early Spring Boot startup lines and no request-level evidence. Request logs returned no entries, so the precise endpoint/startup cause is not yet proven.
- Updated the preflight workflow to emit a progress line before each role request and cleanup, increased request timeout from 20 to 60 seconds, and increased job timeout from 8 to 12 minutes to tolerate Render cold start and make the next failure diagnosable. This does not change transactional gating or cleanup scope.
- New workflow commit: `231f43ddd1f49d99f441129a2ef77f462cd0e67c`. A fresh PR head run is required. Do not treat the previous timeout as proof that cleanup is fixed or broken; it is an inconclusive network/availability failure.


## 7 November 2026 — dedicated branch preflight trigger

- PR #270 did not produce a new staging preflight run after the timeout/diagnostic commit. To make verification deterministic without depending on pull-request workflow-definition loading, the preflight workflow now also triggers on pushes to the exact dedicated branch `phase1/staging-preflight-after-cleanup-fix`.
- This push-triggered run remains non-transactional: `trustedRun` is true only for explicit `workflow_dispatch`; all push/PR events skip transactional fixture provisioning and business mutations. Only five temporary tagged role sessions can be issued and exact run-scoped cleanup is attempted.
- Workflow trigger commit: `9d6ce8dd68044893f1a5a7642cbb56304570685d`. Check its push-triggered workflow run before merging PR #270. No pass is claimed yet.


## 7 November 2026 — Render cold-start diagnosis and role preflight passed

- Confirmed Render workspace `My Workspace` and inspected backend service `kuraliupdates-bazaar` logs. The 6 November 04:43 UTC preflight coincided with a cold start: Spring Boot took 113.099 seconds to start; the Oracle pool connected successfully and Flyway validated all 35 migrations (schema version 34). This explains why the first Buyer token request exceeded its 60-second client timeout. The cleanup request arrived after startup and removed one run-tagged session even though the client had received no token response.
- Corrected the workflow in commit `2c5a922cf88ff28a14a07dad9be59e156202e809`: it now polls `/health/live` for up to six minutes before requesting role sessions. Cleanup count validation now accepts only the safe interval from successfully returned tokens through attempted requests, accounting for a server-side session whose HTTP response was lost. Cleanup remains scoped to the unique run ID only.
- Push-triggered preflight run `42340528387` passed. Logs confirm liveness was UP on the first probe; Buyer, Seller, Delivery, Provider and Admin sessions all passed; cleanup removed exactly 5 sessions from 5 attempted requests and 5 returned tokens. No orders, bookings, inventory changes, OTPs, customer records, or synthetic fixture mutations were performed. Transactional fixture/profile checks were intentionally skipped because this was a push/PR event, not trusted `workflow_dispatch`.
- The PR-triggered preflight and standard CI for this exact head must also complete successfully before merge. Phase 1 remains IN PROGRESS; transactional lifecycle and OTP-driven tests remain outstanding.

## 7 November 2026 — Phase 1 transactional staging evidence

- PR #285 and PR #286 corrected the Oracle cleanup session initialization, Oracle timestamp precision, checkout fixture phone normalization and deployment-readiness stabilization.
- PR #287 added indexed exact product-ID lookup and corrected the delivery E2E to include the seller-pickup confirmation transition before customer delivery OTP.
- PR #288 pinned staging readiness to the actual deployed backend commit; the workflow requires 12 consecutive healthy API/database checks for the expected backend SHA.
- PR #289 enabled the read-only admin approval-queue authorization test on main-branch push events. It is merged as `972f187443cb8bf00ea31428e5f317b62f8ee552`.
- Follow-up workflow commit `bdf53de60e2ca59b92e35cde472f9b4864ad2bbc` resolves the expected backend SHA from Render, so frontend/workflow-only commits do not falsely require the backend to deploy an identical commit.
- Transactional staging run [42365076271](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/42365076271) passed against the verified live backend commit `b491795f9b7a7b0d91d21a3835cc6287e190573f`: readiness passed for two continuous minutes; all **5 tests passed, 0 failed, 0 skipped**.
- Verified scenarios: buyer bargaining/order checkout through seller fulfilment, concurrent rider claim and delivery OTP/replay; Daily Help competing booking for one slot, start OTP/replay and completion; multi-seller rollback; concurrent last-stock checkout/no oversell; admin approval queue access for ADMIN and denial for BUYER/SELLER.
- Artifact: [phase1-staging-transactional-e2e](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/42365076271/artifacts/13571925468). Cleanup is part of the Playwright lifecycle hooks; the workflow and report completed successfully.
- This verifies the exercised staging scenarios only. It does not close the exhaustive endpoint/IDOR matrix, two-distinct-agent checkout-group race, separate Oracle schema isolation, backup/restore, India production residency, secret rotation or qualified professional sign-off.

**Phase 1 disposition remains IN PROGRESS.** Continue with the remaining P1-A authorization/PII matrix and P1-C gaps; do not infer Phase 0 or production release closure from this run.


## 7 November 2026 — staging E2E readiness latency optimization

- Inspected exact job logs for main staging run `42365076271`: readiness consumed about 1m55s from 12 consecutive healthy database/API probes at 10-second intervals; the five transactional Playwright tests consumed 2m48s, including a 1m36s buyer/seller/delivery lifecycle.
- The staging workflow is being updated to retain exact deployed-backend SHA matching, HTTP success, API `UP`, and database `UP`, while reducing the stability gate to three consecutive probes at five-second intervals. The outer eight-minute deadline remains for Render cold starts. The intended steady-state gate is approximately 10–15 seconds after the first successful probe.
- The five mutating E2E tests remain serial; parallel execution is intentionally avoided because the tests share staging identities and buyer/seller account history and have run-scoped cleanup.
- No backend, schema, secrets, or staging data are changed by this workflow optimization. The reduced gate must pass exact-head CI and a fresh main staging execution before its timing improvement is considered verified.


## 7 November 2026 — seller onboarding contact verification hardening merged

PR #295 merged as `3297899541d640c90f93561fbba37092fd9c8b3f`. The change requires at least one real verified contact channel before callback requests or application submission, prevents the admin OTP configuration from disabling both channels, and fails new lead creation closed if neither channel is enabled. Exact-head standard CI/E2E and seller-registration quality gates passed; no staging or production business data was changed.


## 7 November 2026 — delivery tracking session-to-profile authorization hardening

- Main base: `3297899541d640c90f93561fbba37092fd9c8b3f`; implementation branch: `phase1/delivery-tracking-session-ownership`.
- Source audit found rider access to order tracking and location updates was matched only by email, despite `DELIVERY_AGENTS.USER_ID` already linking the delivery profile to its owning account. This allowed an old or conflicting email match to act as the rider identity. The tracking read also did not re-check that an assigned rider profile remained ACTIVE, so a suspended profile with a still-live session could continue reading buyer address and live location data.
- The change makes a populated `USER_ID` authoritative for rider/session matching, retains email matching only for legacy rows with no user link, requires ACTIVE status for rider tracking/location, limits rider reads to `ASSIGNED_TO_DELIVERY` and `PICKED_UP` jobs, and treats missing session expiry/user ID as invalid. Buyer tracking and buyer-only delivery OTP behavior remain unchanged.
- Regression coverage added for stable user-ID matching, conflicting user-ID/email mismatch, inactive assigned rider denial, email-independent location update, malformed session expiry/user ID, preservation of buyer tracking when a rider profile is inactive, and denial of rider tracking after delivery completion.
- Validation is pending on this PR head. No staging/business records, schema, credentials or deployment settings are changed.


## 7 November 2026 — measured Phase 1 staging E2E latency and warm-up improvement

- Main commit under test: `3297899541d640c90f93561fbba37092fd9c8b3f`; run [#42367988439](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/42367988439) completed successfully with 5/5 transactional tests.
- Measured from job logs: setup (checkout/runtime/dependencies/browser) about 24 seconds; first healthy API+DB response took about 92 seconds after readiness began; the three consecutive exact-commit/API/database probes then completed in about 11 seconds; the five Playwright tests took 3m04s. The job ran about 5m17s; workflow creation-to-completion was about 6m34s including roughly 77 seconds before the job started.
- This distinguishes Render cold-start latency from the stability gate. The new three-probe gate itself is about 11 seconds after the first healthy response; the observed end-to-end readiness interval was about 1m43s, versus the prior measured 1m55s. The observed total improvement in that run was about 12 seconds, not the earlier projected 1m40s. Cold-start variability explains why the end-to-end saving is smaller than the gate reduction.
- Follow-up branch `ci/overlap-staging-warmup-with-e2e-setup` adds a secret-free, read-only, best-effort warm-up job that runs alongside browser setup, plus parallelizes independent read-only E2E assertions. The exact-commit readiness gate remains authoritative. Any additional saving is a target only until a fresh main run measures it.


## 7 November 2026 — Daily Help buyer OTP confidentiality and lifecycle serialization merged

PR #299 merged as `2c3c33c58087e1e9bae46303c576fb23391f6bb9`. The professional status-update response no longer exposes the buyer-held service-start OTP. Status/start/completion mutations use the existing pessimistic booking-row lock, and status movement is forward-only (`PROFESSIONAL_ASSIGNED -> ARRIVING -> READY_TO_START`) with same-state retries idempotent. Exact-head CI passed 293 backend tests, frontend checks/build and browser E2E/read-only smoke checks. Oracle-backed lock contention remains a separate verification gate.


## 7 November 2026 — delivery OTP resend cooldown persistence (PR in progress)

A source audit found the 60-second delivery OTP resend cooldown was stored in a process-local `ConcurrentHashMap`. Separate Render instances and restarts therefore did not share the cooldown. The new slice reuses the existing Oracle-backed `API_RATE_LIMIT_BUCKETS` table (Flyway V33), with a SHA-256 hash of the order/combined-checkout identifier and an atomic `MERGE` using the database clock; no new schema migration is needed. The guard update and OTP rotation share the existing transaction; the old in-memory state is removed. Tests cover two independent service instances sharing one database guard and fail-closed behavior when the guard table is unavailable. Exact-head CI and Oracle multi-session verification remain pending; no staging data is changed.


## 7 November 2026 — delivery partner order-response data minimization (PR in progress)

Delivery endpoints previously reused the broad OrderResponse contract, which included buyer email, coupon/discount and payment metadata, place-provider identifiers, and full item commercial pricing. The delivery portal needs only buyer name/phone/address/location, seller pickup details, item title/quantity, delivery status and route metadata. The new AvailableDeliveryJobResponse is used before claim and exposes only seller pickup details, buyer locality and route metadata; it withholds buyer name, phone, exact address and coordinates. DeliveryJobResponse is used after assignment for available jobs, claim, combined claim and seller-pickup responses and excludes buyer email, payment/coupon data, place IDs, OTP, payout snapshots and item prices. No database or API route change is introduced; frontend mapping defaults omitted non-delivery fields. Exact-head CI and browser checks remain pending.


## 7 November 2026 — delivery onboarding account binding (PR in progress)

A source audit found a legacy public POST /delivery/register path that created delivery profiles without an authenticated user ID, while delivery role/access lookup relied on mutable email/phone matching. The frontend also created a local ACTIVE rider profile before backend approval. The slice removes the legacy registration endpoint and local instant activation; new applications use AuthService's email-OTP verified role-registration path, which stores DELIVERY_AGENTS.USER_ID and starts the profile as PENDING. AuthService role discovery and DeliveryService access use the stable user ID whenever populated; only legacy rows with a null USER_ID retain a verified-account email fallback. A conflicting populated user ID never falls back, and phone matching is removed from delivery authorization. Exact-head CI is pending.


## 7 November 2026 — atomic seller cancellation and stock restoration (PR in progress)

Seller order status updates now lock the order row with the existing PESSIMISTIC_WRITE repository query. Cancellation is idempotent: a repeated CANCELLED request returns the existing order without restoring stock again. Inventory restoration aggregates repeated product lines and locks product rows in deterministic product-ID order; missing products or arithmetic overflow abort the transaction. Cancellation marks order, fulfilment and payment states CANCELLED. Paid orders are rejected because no refund workflow is implemented. Seller cancellation remains limited to PLACED and ACCEPTED_BY_SELLER; READY_FOR_PICKUP cannot be cancelled. Exact-head CI and Oracle runtime contention verification remain pending. Buyer-initiated cancellation is not implemented by this slice.


## 7 November 2026 — buyer-initiated checkout cancellation (merged PR #304)

A buyer cancellation command is added for eligible COD orders. It verifies the authenticated buyer by the order's persisted buyer email, locks the requested order, and for multi-seller checkout locks and evaluates the complete checkout group. The operation is all-or-nothing: every seller suborder must still be PLACED or ACCEPTED_BY_SELLER, unpaid, and not assigned to a delivery agent or combined delivery batch. All item quantities are aggregated by product ID; product rows are locked in deterministic order; inventory is restored once; and all suborders are marked CANCELLED in one transaction. Replays of a fully cancelled group are idempotent. If a seller has already cancelled one suborder, its previously restored stock is not restored again; the buyer command may cancel the remaining eligible suborders. Paid orders are rejected until a refund workflow exists; orders already in fulfilment or delivery cannot be cancelled. No schema change.

Regression coverage added for owner-only access, replay idempotency, paid/fulfilled rejection, stock restoration and multi-seller group atomicity/lock order. These are service-level tests; they do not prove Oracle two-session contention. Exact-head backend/frontend CI and fresh staging transactional verification are required. No live business data or shared staging inventory is modified by the code change itself.


## 7 November 2026 — buyer cancellation portal integration (PR in progress)

The buyer account's Current Order and Order History views now expose a cancellation action only while the buyer-facing status is PLACED or ACCEPTED_BY_SELLER. The action requires confirmation, calls the authenticated buyer cancellation endpoint using the underlying seller-order ID for grouped checkouts, displays server errors, and refreshes order state after success. The buyer order API no longer requires a client-supplied owner ID.

A grouping defect was also corrected: one seller-cancelled suborder no longer causes the entire multi-seller checkout to disappear from the buyer's active orders while other seller orders remain active. The checkout is displayed as cancelled only when all child orders are cancelled. Regression tests cover mixed and fully cancelled groups. No schema or staging data changes.


**PR #304 exact-head verification:** merge commit `cf21ae0b5d711c8e472a7a50afb2d4f4155e1ca8`; PR head `fe486b41b8e5832783f6702f5c072e717386c020`. Backend Maven: 317 tests, 0 failures/errors/skips. Frontend lint and production build passed. Browser E2E: 3 passed, 6 skipped; OTP-driven authenticated scenarios remain skipped because staging OTP capture/suppression is not confirmed. Read-only smoke: 7 passed, 0 failed, with `databaseHealthChecked=false`; it proves only process liveness and anonymous guards. Staging role/fixture preflight passed. Post-merge main staging transactional E2E is tracked separately and must pass before the merge commit is considered staging-verified.


## 7 November 2026 — staging rate-limit probe intermittent HTTP 500

Post-merge staging transactional run `42381776750` targeted backend commit `cf21ae0b5d711c8e472a7a50afb2d4f4155e1ca8`. Exact-commit/API/database readiness passed. Four lifecycle/admin scenarios passed; the Daily Help scenario's first attempt failed because the E2E Oracle rate-limit probe returned HTTP 500, then passed on retry. Playwright marked the run flaky and the workflow failed. This is not a clean staging pass.

Source inspection shows `ApiRateLimitService` performs expired-bucket cleanup synchronously on every 100th successful rate-limit operation. That maintenance delete was allowed to throw through the request path, turning an otherwise successful rate-limit decision into HTTP 500. This is a plausible intermittent trigger; the failed request's Oracle exception was not captured in the workflow output, so do not claim it is conclusively the observed root cause.

The fix in PR (in progress) makes only the periodic expired-bucket cleanup best-effort: rate-limit enforcement remains authoritative and fail-closed, while cleanup exceptions are logged by exception class and do not fail the protected request. A regression test forces the cleanup operation to fail on the 100th call and verifies that an otherwise allowed request still succeeds. Exact-head CI and a staging rerun are required to validate the remediation.


## 7 November 2026 — atomic OTP resend cooldown (P1-C, PR in progress)

Source audit found a read-before-write race in `OtpService.send`: simultaneous requests on separate application instances could both pass `existsRecentOtp` before either OTP row was saved. The new implementation reserves a domain-separated SHA-256 identifier/type bucket in the existing Oracle `API_RATE_LIMIT_BUCKETS` table using an atomic `MERGE`, a sentinel window and database-clock expiry. A unique-key first-insert race retries once; an active cooldown returns 429; unresolved database errors fail closed with 503. The historical OTP-row check remains as a compatibility guard. Reservation and OTP persistence share the existing transaction; allowlisted staging E2E cooldown bypass remains unchanged. No schema migration or endpoint change. Unit tests cover reservation denial, duplicate-key retry, fail-closed outage and hashed keys. Exact-head CI, isolated Oracle two-session proof and a clean staging rerun remain required. See [OTP resend cooldown design](OTP-RESEND-COOLDOWN.md).


## 7 November 2026 — consolidated reliability and build-efficiency batch

- PR #310 merged as `ed69c9f4f6289cba6c38b71c364d6f4f1700df29`: OTP resend cooldown now reserves a domain-separated SHA-256 key in the existing Oracle `API_RATE_LIMIT_BUCKETS` table using an atomic MERGE and database-clock expiry. Active cooldown returns 429; unresolved persistence/first-insert race failures return 503. Raw identifiers are not stored. The existing allowlisted staging E2E bypass and historical OTP-row compatibility check remain.
- Verification recorded on the PR exact head: backend Maven `clean verify` passed with 324 tests, 0 failures/errors/skips; frontend lint and production build passed. This is CI evidence only. A dedicated isolated Oracle two-session race/expiry/rollback test and a fresh post-merge staging transactional run remain required; do not label the mocked race tests as Oracle concurrency proof.
- The affected-portal build classifier is being consolidated into the next PR on current main. It maps role-owned components and API modules to the five role portals, excludes backend/docs/tests/workflows/build-support paths, and deliberately fans unknown frontend runtime paths out to every portal. Missing Vercel commit metadata remains fail-open (build).
- Vercel project Ignore Build Step configuration is not changed by repository code. Each project root and command must be inspected and configured separately, then verified with a no-op and affected-portal deployment before claiming operational savings.
- Phase 1 remains IN PROGRESS. Full authorization/IDOR coverage, isolated Oracle concurrency/rollback evidence, public abuse/privacy controls and the remaining authenticated role journeys are not closed by this batch.


## Vercel deployment inventory — 7 November 2026

Read-only inspection found six Git-linked Vercel projects for this repository: `kuraliupdates-bazaar`, `kuraliupdates-buyer`, `kuraliupdates-seller`, `kuraliupdates-delivery`, `kuraliupdates-daily-help` and `kuraliupdates-admin`. Their latest deployments all reported `READY` with target `production` at inspection time.

Against current main (`ed69c9f4f6289cba6c38b71c364d6f4f1700df29`), Buyer was deployed at current main; Delivery was at `cf21ae0b5d711c8e472a7a50afb2d4f4155e1ca8` (3 commits behind); Bazaar, Seller, Daily Help and Admin were at `b675c225d12e4f5ccfaa301d97ae81fb6d300bf9` (4 commits behind). These are provider metadata observations, not runtime smoke tests. No deployment was triggered and no project setting was changed.

The inspected project-detail response did not expose `rootDirectory` or `commandForIgnoringBuildStep`, so the ignore-build command has **not** been enabled. Obtain authoritative settings for all six projects and verify the script is available from each configured root before configuring. A READY deployment is not necessarily current with main.


## PR #313 merged — 7 November 2026

PR #313 was squash-merged to main as `0d50ee68a39c85d0fbadffeae92e74a0bc187fa2`. It consolidates the affected-portal build classifier, regression coverage for the Vercel Ignore Build script, and moves the shared staging concurrency lock to the browser E2E job so frontend/backend CI can run in parallel while staging E2E remains serialized.

Exact PR head `ff11e6f7845f6ec93df381b197ed53f6a0ba7309` passed the full CI/E2E workflow and Seller registration quality gates:
- Backend full Maven suite: 324 tests, 0 failures/errors/skips.
- Frontend checks: TypeScript, regression suites, shared production build, portal-impact tests and Vercel Ignore Build decision tests passed.
- Browser E2E: 3 passed, 6 skipped. OTP-driven login remained skipped because staging email suppression/capture was not confirmed.
- Read-only smoke: 7 passed, 0 failed; `databaseHealthChecked=false`, so this is not a DB-readiness result.
- A fresh main transactional staging run before the merge passed 5/5 scenarios with exact backend commit and database readiness verified.

Post-merge main commit `0d50ee68a39c85d0fbadffeae92e74a0bc187fa2` has backend Maven, frontend checks and Seller quality gates passed. The post-merge staging transactional workflow #42 completed successfully: three consecutive exact-commit/API/database readiness probes passed for the deployed backend SHA ed69c9f4f6289cba6c38b71c364d6f4f1700df29, followed by 5 passed / 0 failed / 0 skipped lifecycle/admin scenarios in 2.0 minutes. The merge commit contains no backend changes, so the deployed Render backend correctly remained at the prior backend SHA. This verifies the post-merge main staging workflow for the covered synthetic scenarios. Vercel has no deployment record for the merge SHA; no production deployment was triggered and no Vercel project settings were changed.

Phase 1 and Phase 0 remain IN PROGRESS. The build optimization is not operationally activated until all six Vercel project roots and Ignore Build Step commands are authoritatively verified.


## PR #314 merged — public abuse-control regression evidence — 7 November 2026

PR #314 was squash-merged to main as `8dbe3371c29a8785e04f4755fe0f531e06682680`. Exact PR head `d64ac5d2795f258bbfb8a8405882796293c549fa` passed full CI/E2E and Seller registration quality gates. The backend suite passed 327 tests with zero failures/errors/skips; the new SearchAnalyticsControllerTest passed 7/7 and SellerOnboardingLeadControllerTest passed 4/4. Frontend checks and browser E2E passed; OTP-driven authenticated journeys remain skipped where staging capture/suppression is not confirmed.

The next P1-A slice extends bargaining chat ownership regression coverage to list and notification read paths. Phase 1 and Phase 0 remain IN PROGRESS.


## 11 November 2026 — multi-profile session role binding (implementation in progress)

Source review found that Flyway V35 added `USER_SESSIONS.ACTIVE_ROLE`, but ordinary OTP sessions did not populate it and portal handoff returned the original session. The filter therefore fell back to the account's primary role. The fix binds new OTP sessions to an account-verified role and makes portal redemption issue a separate target-role session whose expiry is bounded by the source session. Targeted backend unit tests are added. No schema change or shared database access; local test execution is limited by the runner's Java 25/Byte Buddy incompatibility, so exact-head CI is required. See `docs/PHASE-0-ENDPOINT-AUTHORIZATION-MATRIX.md` and `docs/PHASE-0-TRANSACTION-WRITE-INVENTORY.md`.

## 11 November 2026 — Phase 1 local baseline audit

The local repository was clean on `main` at `352286ae66438d1bd6063673945e724cbaed28f7`, matching fetched `origin/main` and the known PR #320 merge. Local verification on this SHA passed the full Maven suite (342/342), TypeScript checks, 40 TS frontend tests across nine files, 25 `.mjs` tests when permitted loopback access was available, the shared Vite build, all five role portal builds and two local mocked Playwright login checks. See `docs/PHASE-1-COMPLETION-REPORT.md` and the testable requirement matrix.

The audit does not close Phase 1. The local E2E suite is a narrow mock-only UI check; current exact-head staging lifecycle evidence, exhaustive route-owner authorization coverage, isolated Oracle concurrency/rollback/migration evidence, seller-document retention/audit acceptance, and the Critical credential remediation tracked in open PR #317 remain outstanding. Open issues #209 and #210 are still relevant. The local audit did not access Oracle, production, secrets or business data. The full local runner passed. Initial PR #321 CI exposed a staging/local Playwright discovery collision; follow-up exact-head CI passed after isolation. Standard PR CI ran only read-only staging smoke (7/7, `databaseHealthChecked=false`) and public browser E2E (3 passed, 7 safety-gated skips); transactional flows remained disabled. Independent review is still required.

## 11 November 2026 — seller draft ownership evidence follow-up

- Added MockMvc/filter-chain regressions for anonymous access and the `GET`, `PUT`, and `DELETE /sellers/me/draft` paths. Tests verify service calls are scoped to the user ID returned by authenticated session resolution, not a caller-supplied query identity.
- Focused draft controller + service tests: 6 passed, 0 failed/errors/skipped. Expanded security suite: 83 passed, 0 failed/errors/skipped. Full backend suite: 345 passed, 0 failed/errors/skipped; package verification passed. These are local unit/HTTP-test contexts and do not prove database behavior.
- Updated `scripts/test-local.sh --security` and `docs/PHASE-1-REQUIREMENT-MATRIX.md`. The broader seller endpoint × role × owner matrix remains partial, as do other Phase 1 groups; no closure or deployment claim is made.
- Exact PR-head CI for commit `8a1e21df5211ff027c8e8fd19eeb8aec8db41a2f` passed: run `43074724582` (backend 345/345, frontend checks/build passed, smoke 7/7 with `databaseHealthChecked=false`, browser 3 passed / 7 safety-gated skipped) and seller-registration gates `43074724713` passed. The browser skips are not passes, and no transaction fixture was enabled.
- Local Playwright now has seven synthetic tests; the latest full `./scripts/test-local.sh --all` run passed all 13 command groups, including E2E 7/7. In addition to login/refresh, it covers rejected OTP state, logout bearer submission and browser-state clearing, rejected-handoff stale-auth clearing, a mocked SELLER handoff, redemption on localhost and rendering an empty synthetic seller dashboard. The external portal hostname is fulfilled with local mock HTML; external network and backend calls remain blocked/mocked. No business mutation or real role authorization is covered by this browser slice. Report: `test-reports/local/run-20261111T185053Z-117645/summary.tsv`.
- The prior code head `9e49fd3df70a8bea3ce7f90a531d1e241446dc51` passed CI/E2E run `43076636454` and seller-registration gates `43076636686`; backend was 345/345, smoke 7/7 with `databaseHealthChecked=false`, browser 3 passed / 7 safety-gated skips. Exact-head CI for `35a9a59d931e9e7d5ab9dd51c5646f9e48d01a87` then passed in run `43078100246` (Spring Boot verification, frontend checks, browser/read-only smoke and frontend lint/build jobs successful). Private report publication was skipped by workflow policy. No transactional fixture ran.


## 12 November 2026 — Render Oracle wallet symlink compatibility fix

- PR #324 merged as `4f6d9426e5fbd1c4be8141c01e3923a20733f526`, but its Render deployment failed at startup with `tnsnames.ora (symbolic links are not permitted)`. Docker image build and Maven packaging succeeded; the application did not start.
- Render's official Docker secrets documentation confirms secret files are exposed at runtime under `/etc/secrets/<filename>`; the deployment log establishes that this service's mounted `tnsnames.ora` entry is a symbolic link.
- Follow-up branch `fix/oracle-wallet-render-secret-symlinks` resolves wallet file paths before opening them and permits a symlink only when its canonical target remains inside the canonical configured wallet directory. It checks regular-file status, readability and non-empty content on the resolved target, and opens that resolved target without following another final-component link.
- Added regression coverage for an in-directory symlink (accepted) and an escaping symlink (rejected). Existing wallet-directory symlink rejection remains in place. No wallet contents, credentials, environment values or exception messages are logged.
- This change affects startup validation only: no database/schema, API, payment, authentication, secret values, hosting region or runtime topology changes. Render staging remains in Singapore; production India-residency gate is unchanged.
- Verification and deployment status for this follow-up must be recorded against its exact PR head. Do not claim Oracle connectivity or backend health until the new Render deployment starts successfully and a read-only health check confirms it.


## 14 November 2026 — latest main checkpoint after PR #357

**Current main commit:** `11556e423a7c0128848ccd4788f2da372fb6ee94` (PR #357 merged). **Tested PR head:** `b82a1d1073da08f268c7c4d3677c376544c2b608`.

### Delivered in PR #357

- Admin CRM customer search and edit with existing customer details prefilled.
- Admin Orders workspace for search/filter, order detail, contact/delivery snapshot updates and eligible unpaid-COD checkout cancellation.
- Controlled pre-fulfilment item quantity updates with inventory row locking and order total recalculation.
- Append-only order event history and private admin-only internal notes.
- Paid-order refund request/reconciliation ledger; no funds are transferred by this feature.
- Durable customer-notice outbox; actual email/SMS delivery worker/provider remains to be implemented and verified.
- Additive Flyway V39 migration for order events, notes, refunds and notice outbox.

### Verification

- CI/E2E workflow `43588014410`: frontend checks/build, backend focused regressions and full backend verification, read-only API smoke and configured browser E2E all succeeded.
- Docker image security gate `43588014452`: passed final image/build-context checks for excluding Oracle wallet and CI fixtures.
- SonarCloud was skipped. PR CI read-only smoke is not Oracle readiness. V39 application to staging Oracle, staging UI acceptance, and Render/Vercel deployment health are not verified by this checkpoint.

### Phase status and next gates

- **Phase 0:** security-hardening milestone delivered; formal phase exit remains OPEN / NOT COMPLETE. Exhaustive route/table/transaction inventories, Oracle migration/live-schema and restore evidence, India production residency, credential rotation/history remediation, and qualified legal/tax/payment/labour sign-offs remain open as recorded in [Phase 0 formal register](PHASE-0-FORMAL-EVIDENCE-REGISTER.md).
- **Phase 1:** PR #357 admin CRM/order-management implementation milestone is merged and exact-head CI passed; overall Phase 1 remains IN PROGRESS. Remaining gates include complete five-role authorization/lifecycle evidence, seller-document retention/access audit and correction E2E, isolated Oracle migration/concurrency/rollback, outbox delivery, staging CRM/order acceptance, abuse/privacy and release approvals.
- **Deployment:** merge confirmed; no Render/Vercel deployment or Oracle migration is claimed. Verify the deployment and database state independently before customer-facing use.

See [Phase 1 completion report](PHASE-1-COMPLETION-REPORT.md), [Phase 1 matrix](PHASE-1-REQUIREMENT-MATRIX.md), and [Phase 0 formal register](PHASE-0-FORMAL-EVIDENCE-REGISTER.md).


## 17 November 2026 — consolidated P1 security batch in progress

- Current main baseline before this batch: `2e8bea0ccfcac00d5a37574310db4d9e95ee4936` (PR #368 merged).
- The single consolidated P1 branch `phase1/consolidated-p1-security-regression-batch` makes Daily Help booking identity server-authoritative: authenticated account name and phone are persisted, while the customer-selected service address/locality remains request data. It adds negative regressions for client-supplied name spoofing and blank account name.
- Exact-head CI is required before merge. No Oracle, shared staging business data, secret, schema or deployment mutation is part of this code change.
- Phase 1 remains IN PROGRESS. Full endpoint × role × owner coverage, trusted five-role browser journeys, isolated Oracle contention/rollback/migration proof, seller-document access/retention acceptance, notice outbox delivery, and India production-residency/legal/operational sign-offs are not closed by this batch.


## 26 November 2026 — buyer experience refresh in progress

- Base main commit: `5d0bb5c66c0bec7ec3f33c76b2753144249a7d76` (PR #418 merge).
- One implementation branch: `feat/buyer-experience-complete-refresh`; PR #419 is open.
- Buyer web changes: catalogue-backed search suggestions, explicit unit-price derivation for supported catalogue units, and category discovery in product details. Existing Buy Again, saved items, seller comparison, bargaining, cart/checkout and order tracking are retained.
- No backend/API/schema/payment/order-state change or migration is intended. Loyalty/referrals and iOS are excluded.
- Local TypeScript, unit/regression and buyer build checks are recorded in the branch session; exact-head GitHub CI, browser E2E, Render/Vercel deployment and staging runtime evidence are not yet verified.


## 29 November 2026 — seller portal PR #450 follow-up

PR #450 remains open. Its previously verified exact head passed frontend TypeScript/build/regression checks, browser E2E/read-only smoke, backend verification, dependency/CodeQL/ZAP scans and Docker image checks. A subsequent same-PR change adds post-failure authoritative reloads for purchase-bill item actions, returns, payments and SellerPortal order/payment mutations, plus a mobile invoice review layout adjustment and regression assertions. Re-run and record all gates against the new exact head before merge. Manual accessibility, real-device responsive/performance checks, complete source/API/authorization inventory and seller pilot approval remain open. No deployment, Oracle migration, production readiness or India residency is implied.

## 29 November 2026 — PR #450 additional mutation recovery

The same seller redesign PR now reloads authoritative complaint state after a failed seller response (while retaining the response draft), reloads UPI destination/payment settings after an uncertain destination save, and reloads purchase-bill/invoice state after an uncertain inventory-post action. Focused regression assertions were added. These changes do not provide backend idempotency.

PR #450 remains open and blocked on exact-head automated verification and human release gates. W0 route/API/authorization/ownership/state-transition inventory, complete semantic token implementation, full seller-action state coverage, manual accessibility/device/200% zoom/low-end Android checks, seller pilot and owner approval are not complete. No staging rollout or production deployment is claimed.


## 29 November 2026 — PR #450 seller mutation and navigation hardening

The existing seller redesign branch adds read-back/reconciliation after uncertain seller document, address, store-availability, product and discount mutations. Invalid discount values are rejected before the action enters its pending state, fixing a path that could leave the control busy. Seller workspace selection now survives a page refresh within the same browser tab; the unsaved Add/Edit Product form is not persisted. Regression assertions cover these behaviors.

The exact-head automated suite must be rerun for these latest commits. The earlier exact-head checks remain valid only for their recorded SHA. Manual responsive/accessibility/200% zoom/low-end Android checks, complete source/API/authorization inventory, full semantic token audit and owner-approved seller pilot remain open. No deployment or production acceptance is claimed.


## 29 November 2026 — seller operations follow-up in progress

Branch `feat/seller-simple-navigation-notifications-refunds` (base `299ccb591edd1f636ee334bb0e176d02c89e2259`) begins a frontend-only seller usability follow-up:
- Four primary seller sections: Home, Orders, Products, Store & support, with secondary links retaining existing capabilities.
- Dedicated Store settings workspace for availability/address; existing payment/refund records are exposed in Payments & refunds.
- Opt-in browser notifications for newly detected orders while the seller portal is open; this uses existing 15-second polling and is not background push/durable inbox.
- Inventory adds direct low-stock/out-of-stock summary filters and explicit per-product stock health labels; stock quantity changes continue through the existing product edit flow.
- Complaints and bargaining are grouped under Store & support but continue to use separate existing APIs.

Pre-fulfilment item-level out-of-stock partial refunds are **not implemented**: existing payment refund records are payment-scoped and return cases are post-delivery. A dedicated Orders-domain contract and tests are required before safely exposing partial refund actions. Seller-direct payments and externally executed seller refunds remain unchanged.

Initial code checkpoint: `6a920cfa3780d572ab6294770ce206a2bdc83da2`. Exact-head CI, human accessibility/device checks, seller pilot, Oracle-backed authorization evidence and deployment are not yet verified. No migration or runtime change is included.


## Exact-head verification checkpoint — 29 November 2026

**PR #453 head:** `8f0a0bbb1a7eafea21fe5f593c2f9fa8577ec278`.

Automated workflows on this exact head completed successfully:
- Frontend checks: TypeScript, registered regression suites (including seller experience), and production build passed.
- Backend Maven verification: 478 tests, 0 failures, 0 errors, 0 skipped; `BUILD SUCCESS`.
- Read-only staging API smoke: 8 passed, 0 failed. Scope was liveness, database-backed readiness and anonymous-access guards; catalogue/availability probes were intentionally skipped.
- Browser E2E: 5 passed, 7 skipped. OTP-driven login scenarios remained skipped because staging email suppression/capture was not confirmed. The skipped tests are not passes.
- Dependency vulnerability scan passed.
- CodeQL JavaScript/TypeScript passed; CodeQL Java/Kotlin passed.
- OWASP ZAP staging baseline passed.
- Backend Docker image security gate passed, including image/build-context exclusion checks; source-size/duplication and TypeScript/Java complexity reports completed successfully.

This exact-head CI is not a manual seller acceptance, Oracle-backed two-seller authorization test, stock concurrency/ledger proof, screen-reader/physical-device/200% zoom test, seller pilot, or production deployment. No migration or deployment was performed. Pre-fulfilment item-level out-of-stock partial refunds remain unimplemented for the API-contract reasons above.


## 29 November 2026 — PR #453 pre-fulfilment item adjustment source update

PR #453 source now contains the pre-fulfilment seller unavailable-item flow (buyer approval not required), accepted-order priority and order item view, buyer refund destination submission, seller-executed external refund states and Oracle V61 migration source. This supersedes the earlier note in this document that this workflow was not implemented.

The current implementation uses separate Orders-domain adjustment batch/item/event tables, order/item locks, seller-scoped idempotency, cumulative unavailable quantity checks, server-side amount calculation, encrypted refund destinations and audited seller reveal. Unpaid orders receive an adjusted payable without refund. Paid orders require buyer refund details and seller-reported external transfer reference. No platform fund movement is introduced.

**Status:** source implementation in progress; exact-head CI and code review pending. V61 has not been confirmed applied to Oracle. No transactional staging test, external bank/UPI verification, production deployment, two-seller Oracle matrix or seller pilot is claimed.


### Exact source checkpoint — PR #453, 29 November 2026

- Latest inspected source head: `566a2895af5ded168dff40d720ff053e53876129`.
- Current-head CI workflows were queued at checkpoint time; no current-head pass is claimed.
- Intermediate head `84b6e777b923abcfaba547c1aee00ae46bf4caa4`: frontend checks passed; backend Maven build/test passed with 487 tests, 0 failures/errors/skips, including 7 seller-adjustment negative-path tests and 2 AES-GCM destination tests. Browser E2E was cancelled because a newer commit superseded it; Java CodeQL and some Docker checks were still in progress at last poll.
- Subsequent source updates separated delivery/final-balance refund from item value, updated buyer/seller breakdown display, and added further UPI payment-state guards. They require a fresh exact-head run.
- PR remains draft/unmerged. No Oracle V61 migration, staging transaction journey, production deployment or seller pilot is claimed.


### PR #453 exact-head verification — 29 November 2026

- Verified source head: `a62f04171959f3cadf22c5e4c478a8c6f6c20ca8`.
- Frontend checks: TypeScript, registered regression tests and production build passed.
- Backend Maven: `BUILD SUCCESS`; 490 tests, 0 failures, 0 errors, 0 skipped. Includes 10 seller-order-adjustment negative-path tests and 2 AES-GCM encryption/tamper tests.
- Read-only staging API smoke: 8 passed, 0 failed. Scope was API liveness, database-backed readiness and anonymous-access guards; catalogue/availability probes were intentionally skipped.
- Browser E2E: 5 passed, 7 skipped. OTP-driven login and transactional flows were skipped because staging-only OTP email suppression/capture was not confirmed. Skipped tests are not passes.
- Dependency vulnerability scan, CodeQL Java/Kotlin, CodeQL JavaScript/TypeScript, OWASP ZAP staging baseline, Docker image/build-context exclusion checks, TypeScript/Java complexity reports, source-size/duplication reports, and role-session/synthetic-fixture preflight passed.
- Private Playwright report publication was skipped by workflow configuration; this is not a test failure.
- This CI does not validate Oracle V61 migration execution, real seller/buyer transactional journey, two-seller Oracle authorization/concurrency, bank/UPI transfer or production deployment. V61 remains unapplied; PR remains draft/unmerged.


### Final PR #453 exact-head verification — 29 November 2026

- Latest source head: `e5bbe29b207b72bf065ef40bca46243ac2a6bb6a`.
- Frontend TypeScript, registered regression tests and production build: passed.
- Backend Maven: `BUILD SUCCESS`; 490 tests, 0 failures, 0 errors, 0 skipped.
- Read-only staging API smoke: 8 passed, 0 failed. Only liveness, database-backed readiness and anonymous-access guards were exercised; catalogue/availability probes were intentionally skipped.
- Browser E2E: 5 passed, 7 skipped. OTP-driven login/transactional scenarios remain skipped because staging email suppression/capture is not confirmed. Skipped scenarios are not passes.
- Dependency scan, CodeQL Java/Kotlin and JavaScript/TypeScript, OWASP ZAP staging baseline, Docker image/build-context exclusion checks, source-size/duplication, TypeScript/Java complexity and role-session/synthetic-fixture preflight: passed.
- The E2E job uploaded its Playwright report artifact. The separate private-report publication check was skipped by workflow configuration.
- V61 has not been applied to Oracle. No Oracle transactional migration test, full authenticated buyer/seller adjustment/refund journey, two-seller Oracle IDOR/concurrency matrix, bank/UPI verification, production deployment or seller pilot is claimed.
- PR #453 remains draft/unmerged pending Oracle and manual release gates.


## 30 November 2026 — seller form labelling follow-up

A single follow-up PR is in progress to make all seller form fields visibly labelled. Product add/edit and bill discount forms now have explicit labels; stock quantity explains physical available units, zero/out-of-stock behavior and the selected pack unit. Manual purchase-bill entry fields are labelled. Existing labels across order, refund, returns, complaints, payments, address and inventory workspaces are retained. Automated regression assertions are added. No backend/API/schema/payment/auth/hosting changes. Exact-head CI and PR review remain pending; no deployment or seller acceptance is claimed.


## 30 November 2026 — purchase bill OCR accuracy work
A consolidated PR adds separate mobile camera capture and existing image/PDF selection, conservative table-row OCR parsing, restaurant/POS receipt classification, exclusion of business/tax/total metadata from inventory candidates, and readable seller-side API errors. The sample receipt is represented by synthetic OCR text tests only; the original uploaded image is not committed. OCR suggestions still require seller confirmation. Exact-head CI and staging verification remain pending.

## 30 November 2026 — PR1 G1 financial contract baseline

- G0 owner decisions are confirmed: current `main` at `a5a39f4d0fe4a170e1564661286e3ea193c39668` is authoritative; post-order corrections preserve the immutable original snapshot and use linked append-only adjustments/reversals/credits or correction documents.
- G1 defines component/charge vocabulary, owner/payer/supplier/collector/beneficiary roles, INR rounding/allocation, rule approval lifecycle, disabled feature flags, invoice document vocabulary and all twelve plan §4.2 CA/business decisions as named fields/open questions.
- Java types and draft DTOs are additive contract artifacts only. No controller, endpoint, calculation, persistence, migration, checkout behavior, tax/fee activation or shared-environment change is included.
- Canonical contract: [Order Financial Contract](ORDER-FINANCIAL-CONTRACT.md).

## 30 November 2026 — PR #469 financial contract merged; PR3 reconciliation implementation

- PR #469 merged to `main` as `b31e7b1eb4b03c6d093821743f6e93c0bb258d2f`. It adds the financial component/rule vocabulary, draft configuration DTOs, disabled feature flags and canonical contract documentation. Exact-head CI (505 backend tests), frontend checks/build, browser E2E/read-only smoke, security scans and Docker gate passed.
- PR3 branch `feature/pr3-admin-reconciliation-invoice` is implementing G6/G7: admin seller search and order reconciliation over immutable snapshots/ledgers, source-level order detail, read-only selected-seller monthly statement preview, idempotent seller-specific statement issuance, and admin PDF/email-status access.
- The existing PDF is still a commercial seller billing statement and expressly not a GST/tax invoice. No tax rates, legal supplier treatment, GST amounts or statutory invoice claims are activated.
- Invoice issuance creates a durable outbox event, but repository audit found no configured email provider worker. Outbox status remains PENDING and UI/API state that delivery is not enabled/not sent. Do not treat PENDING as delivered.
- No migration, Oracle operation, staging data mutation, Render deployment or Vercel production deployment is claimed. PR3 exact-head CI and review are pending.


## 30 November 2026 — PR4 G8/G9 implementation in progress

- PR3 (#470) merged as `db1d8ecdcc31cd10d8caa001024cdbd98010f4ed` and Render deployment for that commit is live. Exact merged-head CI, security and Docker gates passed.
- PR4 branch: `feature/pr4-financial-reports-refunds-reversals`. G8 adds a read-only admin report separating snapshot GMV, net commission revenue, seller platform charges, invoices/credit notes/outstanding, verified seller prepaid receipts/allocations/restorations and seller-reported refunds.
- G9 corrects proportional commission reversal basis to use net commission basis, adds reversal for seller-reported completed unavailable-item refunds (excluding delivery-fee refund), and restores invoice-allocated prepaid via idempotent linked ledger credits when an admin credit note is issued.
- Invoice outstanding and subsequent prepaid allocation now account for issued credit notes. Original invoice and allocation rows remain immutable.
- Buyer platform fee and delivery revenue recognition remain unresolved; tax is only reported when component status is explicitly CONFIGURED. No tax rates or statutory invoice behavior are enabled.
- V68 adds nullable `ADMIN_ORDER_REFUNDS.COMMISSION_REFUND_BASIS` for admin-entered product-only refund basis; historical rows remain NULL/unknown. The migration is in PR4 but has not been applied to staging/production. No Oracle operation, staging mutation or deployment is included. Exact-head PR4 CI/review is pending.


- Reversal timing safeguard: unavailable-item refunds reported before commission accrual reduce the first commission basis; refunds reported after accrual append a linked commission reversal. Percentage platform-fee basis is reduced only before accrual. Post-accrual seller platform-fee reversal is not automated because the existing V64 charge schema supports only non-negative PLATFORM_FEE entries; policy/schema approval is still required.


- PR4 includes additive migration V68 for `ADMIN_ORDER_REFUNDS.COMMISSION_REFUND_BASIS`; it persists product-only refund basis separately from total refund amount. Admin-processed refunds reverse an existing commission accrual or reduce a later first accrual. V68 has not been applied to staging.



## 1 December 2026 — financial workstream merged; mobile seller/admin UI corrections

### Financial PR1–PR4 completion (source/merge evidence)

- PR #463 (PR1) merged as `fbfbc89ab114f79d0453ec8f7117b210efac07c5`: immutable order-time financial snapshots/components, calculation/reconciliation foundation and V67 migration source. Checkout snapshots preserve historical values and commercial terms; tax and buyer-fee rules remain disabled/unconfigured.
- PR #467 (PR2) merged as `a5a39f4d0fe4a170e1564661286e3ea193c39668`: buyer- and seller-scoped read-only financial summary APIs and shared order financial breakdown UI. Historical orders without snapshots are identified as legacy/unavailable rather than reconstructed.
- PR #470 (PR3) merged as `db1d8ecdcc31cd10d8caa001024cdbd98010f4ed`: admin seller directory/order reconciliation, source inspection, read-only seller-period preview, idempotent commercial statement issuance, PDF and outbox status. Statement is not a GST/tax invoice; email outbox remains pending without a verified provider worker.
- PR #471 (PR4) merged as `d47745698911a9890100b3b81a730fc6455415b9`: admin financial reporting, proportional commission reversals, unavailable-item refund basis handling, idempotent invoice credit notes and linked prepaid restoration. V68 is additive source but has not been applied to staging/production.

### Mobile UI and seller selection follow-up

- Direct-to-main commits `ce56b30f9aabb7061b33053344622511a1d8ff6b`, `77947f36a0533a243cfe181d75d743c14dba06a3`, and `b735a8018728c6935d64c5af2978b7c4c7e9f972` constrain Seller Orders cards and the shared order financial breakdown: cards/panels use min-width/overflow guards, financial rows use a wrapping label/value grid, and expanded details take the available width.
- Commit `1b949255ebc5dc4e8ed8b5e8491c9dfe671c601c` updates `src/components/Admin/AdminSellerBilling.tsx`: admin searches sellers by store name, owner, email or seller ID through the existing admin seller-directory endpoint, selects a returned seller, and sees store name/owner/email/ID populated from that selected result. Seller ID is no longer free-typed in this form.
- Commit `0e4a14300efdf3ad2fbfbcf307272bd5acd5e9cb` adds min-width/overflow constraints to the admin prepaid, seller-fee and invoice sections; date/month fields and action buttons adapt to narrow viewports.
- These UI commits were written directly to `main`, not merged through a PR. The reported Vercel contexts for the relevant commits failed with `build-rate-limit` across all six frontend projects. This is a provider quota/deployment blocker, not a confirmed application build failure. No successful frontend build or deployed mobile rendering is claimed.

### Remaining release gates and accounting boundaries

- V67 and V68 staging/production schema application and isolated Oracle validation must be independently verified; do not infer migration application from merge.
- Re-run frontend lint/build and browser tests after Vercel quota is resolved; test 320/375/390/430 px widths and real iOS Safari/Android browser rendering. Seller search and fee-save must be tested against the live admin API.
- Buyer product payment remains seller-direct. Product GST is seller-side supply tax. KU commission and seller platform charges are separate. Buyer platform fee/delivery revenue recognition remains unresolved pending supplier/tax classification and CA approval.
- No GST rates, tax classifications, statutory tax invoice behavior or buyer platform fee are activated by these PRs. Seller statements remain commercial statements. Email delivery is not implemented/verified; PENDING is not SENT.
- No staging migration, production deployment, or successful Vercel deployment is evidenced by the mobile UI commits.
