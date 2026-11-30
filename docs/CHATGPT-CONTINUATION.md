# Engineering handoff — KuraliUpdates

## Latest handoff — 1 December 2026 (financial PR1–PR4 and seller order UI PR #472 merged)

- Main includes PR #463 (V67 immutable financial foundation), #467 (buyer/seller financial transparency), #470 (admin reconciliation and seller commercial statements), #471 (financial reports/refund reversals/credit notes/prepaid restoration) and #472 (single visible seller order card workflow).
- Latest merge SHA: PR #472 `d248645a5f96978933ae6c0d6507ca30961f359c`. Exact-head CI passed backend, frontend, build, browser E2E/read-only smoke, CodeQL Java/JS, dependency, ZAP, Docker and source/complexity checks. SonarCloud and private report publication skipped.
- PR #472 is UI-only: no backend/API/database/payment semantics changed. Seller order cards show products, charges, financial breakdown and payment state inline; UPI actions and COD collection instructions are visible.
- Read [Current State](CURRENT-STATE.md) for the authoritative release caveats and [Seller revenue/billing reference](SELLER-REVENUE-BILLING-IMPLEMENTATION-PLAN.md) for the completed PR1–PR4 design and operational boundaries.
- **Do not claim deployment or migration from merge/CI:** verify Render/Vercel exact deployed SHA; V67/V68 are source migrations and their Oracle application/isolated validation remain unverified. No real-device acceptance or email provider delivery is claimed.
- Keep buyer-to-seller direct payments. Product GST remains seller-side supply tax. No tax/fee defaults are activated; buyer platform fee/delivery classification awaits CA decisions. Seller PDF is a commercial statement, not a GST invoice; PENDING outbox is not email delivery.
- Next: validate V67/V68 against isolated Oracle and recovery procedures; verify deployed SHA; test admin seller selection/fee save and seller invoice/refund workflows using approved synthetic staging data; complete accessibility/device and two-seller authorization review.


## Latest handoff — 29 November 2026 (seller PRs #450 and #451 merged)

- PR #450 seller workspace redesign merged to `main`: `4e2275b83ead897ef614eaa6a4fbedee26e742dd`.
- PR #451 seller ownership/accessibility follow-up merged to `main`: `6a2045b201b248dd2ee093cdc1656cfcbd9a773e`.
- PR #451 exact-head automated verification passed: 478 backend tests; frontend TypeScript/regressions/build; browser Playwright E2E; dependency scan; CodeQL Java/JS; OWASP ZAP staging baseline; Docker image, complexity and source audits.
- PR #451 changes tests, seller-web labels/dialog semantics/scoped styling and documentation only. No production backend logic, API, DTO, schema/migration, auth/session, payment/refund, hosting or runtime topology changes. Preserve seller-direct payments and seller-executed refunds.
- **No production deployment or end-to-end live seller acceptance is claimed for merge SHA #451.** Verify provider deployment state against the exact merge SHA before any rollout claim.
- **Accepted but still-open seller risks:** Oracle-backed two-seller IDOR integration matrix; exhaustive route-to-repository and indirect child-row audit; bargaining/chat and onboarding/document trace; route aliases/deep links/history/refresh/expired-session audit; modal focus containment/restoration; human keyboard/screen-reader/contrast checks; responsive 320–1024+ px and 200% zoom; low-end Android/slow-network profiling; consented seller pilot and owner rollout approval.
- Next technical priority: create isolated Oracle-backed two-seller fixtures and test product/order/discount/document/payment/complaint/return/invoice ownership. Then close chat/onboarding/navigation trace gaps and accessibility/device validation.
- Broader Phase 0/production gates remain open: Oracle schema and backup/restore evidence, wallet/credential remediation and rotation, India production residency/vendor-flow verification, professional Indian legal/tax/labour/payment review, seller document scanning/retention, onboarding acceptance and notification/refund reconciliation.
- Work remains WEB ONLY. Preserve seller-direct payments and seller-executed refunds. Do not alter backend API/schema/payment/auth/hosting topology without explicit approval.
- Read [Seller Portal Source Inventory](SELLER-PORTAL-SOURCE-INVENTORY.md), [Seller Experience Implementation Plan](SELLER-EXPERIENCE-IMPLEMENTATION-PLAN.md), [Seller Experience Design System](SELLER-EXPERIENCE-DESIGN-SYSTEM.md) and [Current State](CURRENT-STATE.md) before continuing.

Keep this file concise and current. Durable architecture, risks and detailed discovery live in linked documents.


## Latest handoff — 22 November 2026

The current execution checkpoint is PR #382 merge SHA `65918519b5a17c51299e80545a77351216a5fdce`. Read [Security release checkpoint](SECURITY-RELEASE-2026-11-22.md) first; it supersedes the historical execution checkpoints later in this file where they conflict.

- Six Vercel web projects are READY and Render backend is LIVE on the merge SHA; owner-designated environment remains shared staging.
- Oracle logs confirm Flyway V43–V46 applied to schema ADMIN, now at v46.
- Main CI #45007469777 failed: admin document and approval-queue E2E requests expected 200 but received 403; 4 passed, 2 failed, 6 skipped. Transactional lifecycle suite disabled.
- Oracle recovery #45007469765 failed before cleanup/rollback checks because synthetic seller-session issuance timed out after 30 seconds.
- Work scope is WEB ONLY. Do not inspect or modify iOS unless explicitly asked.
- User preference: group related work into one comprehensive PR; do not claim a test, migration, deployment or compliance gate passed without direct evidence.
- Next priority: diagnose admin 403, fix Oracle recovery timeout, then rerun exact-SHA role E2E and isolated transactional Oracle recovery. Keep trusted proxy CIDRs unset until the actual proxy chain is verified.


Keep this file concise and current. Durable architecture, risks and detailed discovery live in linked documents.

## Mandatory operating standard

Before every coding, refactoring, review, test or release task, read [ENGINEERING-OPERATING-STANDARD.md](ENGINEERING-OPERATING-STANDARD.md), [INDIA-PR-GOVERNANCE.md](INDIA-PR-GOVERNANCE.md), [CURRENT-STATE.md](CURRENT-STATE.md), [AGENTS.md](../AGENTS.md) and relevant domain docs. Every PR must use the mandatory India/data/security/product-quality template. Production hosting target is India; current region claims require resource-by-resource evidence.

## Repository and runtime

- Repository: https://github.com/imgupta/kuraliupdates-bazaar
- Main branch: main
- Website: https://kuraliupdates.com
- API: https://kuraliupdates-bazaar.onrender.com/api/v1
- Backend: Render Docker service rooted at backend-java-spring/
- Frontend: Render/Vercel topology must be verified from provider configuration before relying on historical notes.
- Environment: owner-designated shared staging; no transactional tests against real/shared business records.

## Latest execution checkpoint

- Main after PR #264: `4dc3a9219c6f55a869d468c0d33b79ec19f7bced`.
- PR #264 merged after exact-head CI: 235 backend tests, zero failures/errors/skips; `SellerDocumentControllerTest` 14 passed; frontend checks/build and seller-registration quality gates passed; read-only smoke 7/0 with `databaseHealthChecked=false`; browser E2E 3 passed / 9 skipped.
- Phase 0 formal register: `PHASE-0-FORMAL-EVIDENCE-REGISTER.md`; milestone merged, formal closure remains open pending Oracle/backup/restore, hosting residency, secret rotation and qualified professional sign-offs.
- Phase 1 remains in progress. Next PR #265 adds real MockMvc/filter-chain coverage for admin seller-lead list, notes and write routes.

## Locked architecture decision

- Frontend: five independently buildable portals — Buyer, Seller, Delivery, Daily Help Provider, Admin — in one monorepo. Low-cost target is one combined static deployment, subject to route/base/fallback verification.
- Backend: one Spring Boot JVM, one Docker runtime and five enforced domain modules: Identity, Marketplace, Orders, Delivery, Daily Help.
- This is a modular monolith, not five deployed microservices. No five-JVM or five-service deployment unless the owner explicitly changes the decision after cost/resource measurement.
- Communications (email/SMS/Zender/notifications) is a shared adapter capability, not a sixth core domain.
- Keep Oracle initially with strict logical data ownership. No cross-domain repository/table writes.

## Production hosting and data residency

Production target is India for application compute, primary database and production data storage. Read-only Render inspection verified the development backend in Singapore; the static frontend is CDN-served with no single region exposed. Oracle DB, backups and other vendor regions remain unknown. This is acceptable for development/staging; do not migrate the dev environment solely for India residency. Production must use verified India locations and separately assessed vendor/CDN flows. Before production approval, inventory actual regions for app, DB/replicas, documents/object storage, backups, logs, CDN/cache, analytics, email/SMS, support access and disaster recovery; assess subprocessors and transfers. No real customer/seller/worker data in non-approved staging. See INDIA-PR-GOVERNANCE.md.

## Documentation deliverables\n\nEvery code-changing PR updates source-backed canonical Markdown for affected UI, routes, APIs, services, data, integrations, security, architecture and operations. UI specs include exact labels/fields/layout/interactions/responsive states; API specs include contracts/authz/data/transaction/error flows. Word/PDF/PPT packs are generated on demand from the current commit and canonical docs, with source/evidence references. See [Codebase Documentation Standard](CODEBASE-DOCUMENTATION-STANDARD.md).\n\n## Discovery documents

- [Current implementation status](CURRENT-STATE.md)
- [Low-cost implementation plan](LOW-COST-MICROFRONTEND-MICROSERVICES-IMPLEMENTATION-PLAN.md)
- [Domain boundaries](DOMAIN-BOUNDARIES.md)
- [Frontend portal/route inventory](FRONTEND-PORTAL-ROUTE-INVENTORY.md)
- [Backend service dependency map](SERVICE-DEPENDENCY-MAP.md)
- [Data ownership and transaction matrix](DATA-OWNERSHIP-MATRIX.md)
- [Engineering operating standard](ENGINEERING-OPERATING-STANDARD.md)
- [Mandatory India PR governance](INDIA-PR-GOVERNANCE.md)\n- [Codebase documentation standard](CODEBASE-DOCUMENTATION-STANDARD.md)
- [India legal/regulatory/security register](INDIA-LEGAL-REGULATORY-AND-SECURITY-REGISTER.md)

## Phase 0 status

Phase 0 is **not complete**. PR #231 is a merged security-hardening milestone, not a Phase 0 closure: its own scope explicitly left complete method-level IDOR coverage, authenticated transactional E2E, backup/restore, India-only production residency, secret rotation and legal/compliance review open. Its merge must not be interpreted as satisfying the Phase 0 exit criteria. Partial source findings are in the domain, frontend, dependency and data ownership documents. Remaining inventories include full controller-method/authz/record-owner mapping; service/repository/entity/table read/write call graph; all transaction boundaries and direct SQL; complete Flyway DDL and live schema verification; scheduled jobs, async, event and WebSocket handlers; integration timeouts/retries/secrets; complete critical workflow traces; frontend context consumer/import/auth-storage map; provider regions/subprocessors/data lifecycle; and qualified review of legal applicability.

Do not begin broad code movement until every endpoint, table writer, task, integration and critical workflow has an owner, dependencies, transaction boundary and appropriate test evidence. Unknowns must remain explicit. Critical/High risks require containment and accountable owners.

## Known critical safety gate

Open PR #84 concerns Oracle wallet/secret handling and explicitly prohibits merge/deploy until replacement secret files and required environment variables are securely configured and validated. Treat tracked wallet/credentials as potentially exposed and rotate via an approved secure process. Do not inspect, print or commit secret material. Do not change Render workspace settings or production secrets without explicit owner approval.

## Next actions

1. Reconcile actual open PR/base status and exact main SHA; do not infer merge from populated merge_commit_sha fields.
2. Continue Phase 0 source inventories and update the evidence documents.
3. Verify provider regions using approved provider configuration access; current regions remain unknown until inspected.
4. Complete endpoint authorization and record-owner tests, data flow and workflow traces.
5. Only after Phase 0 exit, create separate small FE-1 and BE-1 PRs with architecture tests and regression evidence.

## Safety and evidence

Never commit/log secrets, OTPs, tokens, Oracle wallet material or private seller documents. Do not enable mutating E2E until the database target, synthetic identities/data and cleanup are verified. Do not routinely run destructive reset migrations. Claim completion only when source, tests, CI and runtime evidence agree.

## Current consolidated PR continuation

- PR #265's standard CI workflow is still pending with no jobs reported by GitHub; its seller-registration quality gate passed (239 backend tests, zero failures/errors/skips; frontend checks/build passed). It is not merged.
- The consolidated branch phase1/consolidated-security-regression-batch is based on PR #265's exact head so its admin seller-lead filter-chain tests are included with the next grouped regression batch.
- The consolidated changes add Daily Help and Delivery malformed-principal rejection, Delivery Tracking HTTP session/filter-chain tests, and public/admin seller-registration OTP settings privacy/role tests.
- Do not merge until the consolidated PR's exact-head standard CI and required quality gates complete successfully. The earlier PR #265 pending run must not be represented as a pass.
- Continue only after inspecting test logs and failures. Keep authenticated browser E2E skips explicit; do not run destructive E2E or Oracle concurrency against shared staging.
- Oracle concurrency/rollback, backup/restore, production India-region verification, secret rotation and professional legal/compliance sign-off remain separate Phase 0/P1 evidence gates.

### PR #266 verification update

- At code head 14dd0167c61aefa5e307b65d7dcfdfe259292264, seller-registration quality gates run 42218558945 passed: backend Maven 248 tests, zero failures/errors/skips; frontend TypeScript and production build passed.
- Focused tests passed: Daily Help 10, Delivery 5, Delivery Tracking HTTP security 3, OTP settings HTTP security 3, Admin seller-lead HTTP security 4.
- The first attempt exposed a compile error in the OTP settings history mock. It was corrected to return the declared List type; the 248-test pass is from the corrected head.
- Standard CI/E2E run 42218558947 remains pending with no jobs returned. Do not merge or report the PR fully verified until a new exact-head standard workflow completes after this documentation update.


## Immediate continuation — cleanup SQL correction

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


## Latest checkpoint — 7 November 2026: cold-start blocker fixed

- Render workspace access is confirmed and backend service logs were inspected. The prior Buyer timeout was caused by Render cold-start timing: Spring Boot took 113.099 seconds to start; Oracle connected successfully and Flyway validated 35 migrations (schema version 34). The preflight sent its Buyer request before the API was live; a delayed cleanup later removed one run-tagged session created despite the client timeout.
- Workflow commit `2c5a922cf88ff28a14a07dad9be59e156202e809` now waits for `/health/live` (up to six minutes) before any role-token requests and validates cleanup count within the safe bounds of successful responses and attempted requests. Cleanup still deletes only records tagged with that unique run ID.
- Push preflight run `42340528387` passed: all five roles authenticated; 5 of 5 sessions were removed; no orders, bookings, inventory, OTPs, customer records, or fixture mutations occurred. Transactional fixture/profile checks were intentionally skipped for push/PR events.
- Do not close Phase 1. Await PR-triggered preflight and standard CI on this exact head. After merge, proceed to trusted synthetic transactional tests, V32/V33 runtime verification, checkout concurrency/rollback, OTP lifecycle and authorization/privacy gates. OTP-driven browser tests remain skipped until staging email suppression/capture is confirmed.

## Latest execution checkpoint — 7 November 2026

- Current `main`: `bdf53de60e2ca59b92e35cde472f9b4864ad2bbc`.
- PR #289 merged at `972f187443cb8bf00ea31428e5f317b62f8ee552`; its main-push guard now enables admin approval-queue authorization coverage.
- Transactional staging run [42365076271](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/42365076271) passed **5/5, zero skipped** after the workflow resolved the actual deployed backend SHA. The backend remained live on `b491795f9b7a7b0d91d21a3835cc6287e190573f`; the readiness check matched that exact commit and required two continuous minutes of API/database health.
- Coverage includes buyer bargaining/checkout, seller fulfilment, concurrent delivery claim and delivery OTP, Daily Help competing slot booking/start OTP/completion, multi-seller rollback, concurrent last-stock checkout, and admin approval-queue authorization.
- PRs #285–#289 corrected the defects discovered by the earlier staging runs. The earlier failures remain historical failures and are not counted as passes.
- Phase 1 remains open: complete endpoint-method-owner/IDOR review, PII/privacy and public abuse-control review, two-distinct-agent combined-checkout claim race, isolated Oracle-specific concurrency/rollback proof where required, and remaining recovery/operational evidence.
- Phase 0 and production gates remain open for live schema/migration verification, backup/restore, secret rotation, India production hosting/data-flow verification and qualified Indian legal/tax/labour/payment review.

**Next:** continue the source-backed P1-A/P1-D gap audit and take the next bounded authorization slice. Do not start broad architecture refactoring.


## 11 November 2026 — master Phase 1 execution checkpoint

- Baseline: local `main` and `origin/main` were both `352286ae66438d1bd6063673945e724cbaed28f7`; working tree was clean before work. Implementation/evidence changes are on `phase1/local-readiness-and-evidence`.
- Local runner and evidence update was committed as `3f1bc83601a00f30ae83307bbc4d87279b72fa66` and pushed in open PR #321; report traceability followed in `4abbda14c95a32bb7d45fd220b6a0a8ecba213bc`, and the local/staging Playwright boundary fix is `1073969e93dd648cc2a482eb653a88cbab10fe2c`. Initial CI run `43071248030` failed because default staging Playwright discovery included local mock specs. Exact-head CI run `43072296209` passed after isolation: backend/frontend jobs passed, read-only staging smoke 7/7 (`databaseHealthChecked=false`), public browser E2E 3 passed / 7 skipped; transactional flows were guarded off. The full local runner also passed again. Independent review remains required.
- Full requirement/evidence inventory: `docs/PHASE-1-REQUIREMENT-MATRIX.md`; detailed disposition and test evidence: `docs/PHASE-1-COMPLETION-REPORT.md`. Phase 1 remains IN PROGRESS.
- Local tests passed on current main: backend Maven 342/342; frontend TS tests 40/40 across nine files; `.mjs` tests 25/25 with loopback access; TypeScript, shared Vite build, all five portal builds; focused security tests 80/80; Spring Boot package build; local mock-browser suite 2/2. The complete `--all` runner passed all 13 command groups.
- New `scripts/test-local.sh` has the requested backend/frontend/e2e/security/all/report options. The local browser config uses synthetic 401 API responses and blocks non-local requests; staging transactional E2E is not part of `--all`.
- Open evidence gates: exhaustive route × role × owner matrix; complete authenticated five-role journeys; current-head staging verification; isolated Oracle migration, concurrency, constraint and rollback evidence; seller document retention/audit and onboarding E2E (issues #209/#210); Critical wallet/credential work in draft PR #317; Phase 0 residency, recovery and professional review.
- No issue/PR was closed, no shared database or secret was accessed, no staging/production traffic was used, no deployment occurred. Do not declare Phase 1 closed or start Phase 2 until owner sign-off and the evidence gates are resolved.
- Prepared Phase 2 handoff: `docs/PHASE-2-READINESS.md`; it explicitly recommends no implementation until formal Phase 1 closure.

### Seller draft ownership regression follow-up — 11 November 2026

- Added `SellerRegistrationDraftControllerSecurityTest` for anonymous denial and account scoping on draft GET/PUT/DELETE. Session-resolved user IDs are passed to the service; a caller-supplied query ID does not select another draft.
- Verification: draft controller and service tests 6/6; focused security suite 83 passed, 0 failed/errors/skipped; full backend suite 345 passed, 0 failed/errors/skipped; package verification passed. Java 25 requires the repository's `-Dnet.bytebuddy.experimental=true` test argLine. One sandboxed Maven invocation failed to open the shared `~/.m2` artifact lock; rerunning the repository script with approved access passed.
- These tests provide one narrow seller-draft ownership proof. Other seller routes and the rest of Phase 1 remain open. No database, staging, production, secrets, or deployment were touched.
- Exact PR-head CI on `8a1e21df5211ff027c8e8fd19eeb8aec8db41a2f` passed: run `43074724582` (backend 345/345, frontend passed, read-only smoke 7/7 with `databaseHealthChecked=false`, browser 3 passed / 7 safety-gated skips) and seller-registration quality gates `43074724713` passed. No transactional fixtures ran. The follow-up documentation commit must receive its own exact-head CI before the PR is review-ready.
- Local mocked Playwright now has seven passing tests. Coverage includes rejected-OTP signed-out behavior, logout API bearer plus local state clearing, rejected-handoff stale-auth clearing, synthetic OTP sign-in, refresh restoration, authenticated SELLER handoff request, code-in-fragment redemption on localhost and a synthetic empty seller dashboard. Latest full `./scripts/test-local.sh --all` report: `test-reports/local/run-20261111T185053Z-117645/summary.tsv`; all 13 command groups passed, including 345 backend tests, 83 focused security tests and 7 browser tests, with zero failures/skips. No external navigation request reaches the network; the seller destination is route-fulfilled with synthetic HTML. Buyer order, delivery, Daily Help, admin and mutation flows remain untested in the local browser suite.
- Checkpoint branch is `phase1/local-readiness-and-evidence`; prior pushed code head `3fcc78bc56dad299c6b8d1204bbd22cd8b602d11` had exact-head CI/E2E run `43081230696` and seller quality gates `43081230623` pass. Current logout-test/documentation checkpoint is to be committed and pushed; CI must be checked again on that new SHA. Continue from this branch, preserve ignored test reports and other user artifacts, and keep Phase 1 open because broad route ownership, role journeys, Oracle/staging evidence, issues #209/#210 and release gates remain outstanding.
- Exact CI for the prior code head `9e49fd3df70a8bea3ce7f90a531d1e241446dc51` passed in runs `43076636454` and `43076636686`; browser CI reported 3 passes and 7 safety-gated skips. Exact-head CI for `35a9a59d931e9e7d5ab9dd51c5646f9e48d01a87` passed in run `43078100246`: Spring Boot verification, frontend checks, browser/read-only smoke and frontend lint/build succeeded; private report publication was skipped by workflow policy. The browser CI job remains read-only; no transactional fixture ran.


## 12 November 2026 — active consolidated Phase 1 continuation

- Current single follow-up PR: [#323](https://github.com/imgupta/kuraliupdates-bazaar/pull/323), branch `phase1/consolidated-completion`, based on main `488fc2dc800aab7d78b4a45d4c5f737d776bceb0`. PR #322 was closed as superseded after its cancellation tests were carried forward.
- PR #323 includes the source-level wallet remediation previously in #317, including fail-closed startup validation and Docker wallet exclusion. It is not safe to merge/deploy until replacement wallet/credentials are provisioned by authorized owners and runtime Oracle readiness is verified. Credential rotation/revocation and history purge are not performed here.
- #209 scanning/quarantine code and V26 are historical merged work; private ClamAV runtime, retention/audit acceptance and #210 complete seller onboarding lifecycle remain outstanding.
- Exact-head PR #323 tests/CI are not yet verified. Continue all remaining Phase 1 changes in #323 only; no separate implementation PRs. Phase 1 remains open.


## 14 November 2026 — current main handoff after PR #357

- Main commit: `11556e423a7c0128848ccd4788f2da372fb6ee94`; PR #357 merged from tested head `b82a1d1073da08f268c7c4d3677c376544c2b608`.
- Exact-head CI run `43588014410` passed frontend checks/build, focused and full backend verification, read-only API smoke and configured browser E2E. Docker security gate `43588014452` passed; SonarCloud was skipped.
- PR #357 delivered admin CRM customer search/edit with prefilled values, admin Orders workspace, guarded item quantity changes/stock recalculation, event history, admin-only notes, refund reconciliation ledger and durable notice outbox. V39 migration source is merged.
- Next: verify V39 on isolated staging Oracle; run approved synthetic CRM/order acceptance on staging; build/test the notice-outbox delivery worker; validate seller-funded/external refund reconciliation. Do not assume these have happened.
- Phase 0 formal closure remains OPEN. Phase 1 remains IN PROGRESS; #357 completes one admin CRM/order feature milestone, not the entire phase. Keep Phase 2 and production launch gates closed until their respective evidence packs are approved.


## 26 November 2026 — buyer experience refresh

- Continue on PR #419, branch `feat/buyer-experience-complete-refresh`, created from main `5d0bb5c66c0bec7ec3f33c76b2753144249a7d76` after PR #418.
- One consolidated PR only; loyalty/referrals and iOS excluded.
- Current changes: live catalogue-backed buyer search suggestions; safe unit-price derivation; category discovery labelled as non-equivalent recommendations; regression test references updated for current V48 migration and current card/detail action split.
- No backend/schema/payment/order-state changes. Do not add speculative variant selectors until a real backend variant-group contract exists.
- Local frontend checks passed in the active sandbox; rerun all local gates after final changes, then require exact-head GitHub CI. Inspect Vercel preview and Render status only for changed services; do not deploy production or claim staging acceptance without evidence.


## 29 November 2026 — PR #450 seller mutation recovery follow-up

- Continued in the same branch/PR #450; no second PR created.
- Added server-state reconciliation after failed/uncertain purchase-bill item confirm/skip/manual-line, return, payment and SellerPortal order/payment mutations. UI tells the seller to verify the refreshed authoritative state before retrying; this is not backend idempotency.
- Narrow invoice review layout now stacks fields on mobile and uses three columns at the small breakpoint.
- Added seller experience regression assertions. Exact-head CI for the new commits is pending until GitHub Actions completes.
- Still open: full W0 route/API/authorization/role inventory; manual keyboard/screen-reader/contrast review; actual 320/360/390/768/1024+ responsive and 200% zoom checks; Android/slow-network performance baseline; owner-approved seller pilot and rollout. CI is not a substitute for these checks.
- No backend/API/schema/payment/auth/session/hosting/residency/runtime topology change; seller-direct payment and seller-executed refund semantics preserved.

## 29 November 2026 — PR #450 recovery follow-up

Continued the existing seller redesign branch and PR #450. Added complaint response reconciliation with draft retention, UPI destination-save read-back, and purchase-bill posting read-back with an explicit no-blind-retry warning. Added regression assertions. No backend/API/schema/payment/auth/hosting change.

Before merge, rerun exact-head frontend/backend CI, E2E, security and Docker checks. Complete/record the W0 route/API/authorization/ownership/state-transition inventory, then obtain manual keyboard/screen-reader/contrast, 320/360/390/768/1024+ responsive, 200% zoom and low-end Android/slow-network validation, plus owner-approved seller pilot/rollout. Semantic token extraction remains pending until the existing theme/palette is audited. Do not merge or deploy based on prior-head checks.


## 29 November 2026 — PR #450 seller hardening continuation

Latest seller branch follow-up: 5d9ecd00df20be935240b7035ffb88e409af4419 (PR #450, branch docs/seller-portal-large-pr-plan). In addition to order/payment/return/complaint/invoice reconciliation, seller document correction upload, address update, store availability, product create/update/delete and discount create/delete now attempt authoritative read-back after uncertain failures. Invalid discount values are validated before setting the pending state. Workspace selection persists for the browser tab; Add/Edit Product is deliberately excluded because its form draft is not persisted. Added regression assertions and updated the seller plan/design/operations/current-state docs.

The exact-head workflows for this latest follow-up must be confirmed. Earlier exact-head pass a8744bffd919da3e05f3dcd05ea14d2e8fce0175 does not verify the new commits. Human gates remain: full source/API/role/ownership/state inventory, semantic token audit, manual accessibility/contrast, real viewport/200% zoom/Android/slow-network checks, and owner-approved seller pilot. No backend/API/schema/payment/auth/hosting change or deployment is claimed.


## Latest handoff — seller navigation/operations follow-up (29 November 2026)

- Active branch: `feat/seller-simple-navigation-notifications-refunds`, based on main `299ccb591edd1f636ee334bb0e176d02c89e2259`.
- Initial code checkpoint: `6a920cfa3780d572ab6294770ce206a2bdc83da2`; exact-head CI is pending.
- Implemented source slice: four primary navigation sections (Home, Orders, Products, Store & support); Store settings workspace; visible existing payment/refund records; opt-in browser notifications while the seller page is open; low-stock/out-of-stock inventory summary filters and explicit stock health labels after uncertain outcomes; complaints and bargaining grouped under Store & support but kept on their current separate APIs.
- Important boundary: no background push or durable notification inbox. Browser notifications require permission and the seller page to remain open/authenticated.
- Important refund boundary: pre-fulfilment item-level out-of-stock partial refunds are not yet implemented. Existing payment refunds are payment-record scoped; existing item-level return cases are post-delivery. A dedicated Orders-domain contract for item/quantity, buyer notice/consent, amount recalculation, seller ownership, idempotency, concurrency and audit is needed before adding a safe partial refund action.
- No backend/API/DTO/schema/migration/auth/payment/hosting/residency/runtime-topology change. Seller-direct payments and seller-executed refunds remain unchanged.
- Next: finish docs and source review, run exact-head frontend/backend/security/browser workflows, inspect the actual PR head/checks, and leave Oracle-backed authorization, human accessibility/device checks, seller pilot and deployment gates open until directly verified.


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


## 29 November 2026 — PR #453 unavailable-item refund implementation continuation

PR #453 now includes source for seller accepted-order prioritisation, item detail and unavailable quantity selection, Orders-domain adjustment batches/items/events (V61), buyer UPI/GPay/bank destination submission, AES-GCM encryption, explicit audited seller destination reveal, seller external refund attempt/completion/failure controls and buyer tracking status. Buyer approval is not mandatory. Unpaid orders are repriced with no refund; paid orders require seller-executed external refund. All-items-unavailable cancels the order and removes delivery fee; partial unavailability retains delivery fee.

Continue by:
1. Inspect current PR #453 head and all changed files; do not trust the older 8f0/7270 exact-head checkpoint for the current source.
2. Run exact-head frontend, Maven, browser E2E, CodeQL, dependency scan, ZAP and Docker checks; inspect logs on failures.
3. Add/verify backend negative tests for owner mismatch, accepted-only state, quantity bounds/cumulative quantities, idempotency replay/race, order/item locks, refund amount calculation, overlap with existing refunds, duplicate transaction reference, destination encryption/reveal access, and every refund transition.
4. Rehearse V61 on isolated Oracle, including rollback/forward-fix, unique constraints, locking and concurrent attempts using synthetic identities.
5. Validate buyer and seller UI on staging; verify notice outbox delivery separately (the outbox alone is not delivery evidence).
6. Keep PR draft/unmerged until exact-head CI and required review gates pass. Do not deploy or merge based solely on source presence.
7. Preserve seller-direct payments and seller-executed refunds. No platform fund custody, escrow, aggregator or automatic bank/UPI transfer.


### 29 November 2026 exact-head checkpoint — PR #453

Latest source head: `566a2895af5ded168dff40d720ff053e53876129`. The exact-head CI workflows were queued at the checkpoint; poll them before claiming completion. Intermediate head `84b6e777b923abcfaba547c1aee00ae46bf4caa4` had frontend pass and backend Maven 487/487 (0 failures/errors/skips), including new seller adjustment negative-path tests and encrypted destination tests. E2E was cancelled due to a newer commit; CodeQL Java and Docker checks were not all complete. Later delivery-fee breakdown and UPI state guards need current-head verification.

Do not merge until latest exact-head frontend/backend/security/browser/Docker checks pass, then stage V61 in isolated Oracle and execute synthetic buyer/seller refund lifecycle and concurrent negative-path tests.


### PR #453 verified source checkpoint — 29 November 2026

Verified code head `a62f04171959f3cadf22c5e4c478a8c6f6c20ca8`:
- Frontend TypeScript/regression/build passed.
- Backend Maven `BUILD SUCCESS`: 490 tests, 0 failures/errors/skips.
- Read-only staging API smoke: 8 passed, 0 failed (liveness, DB readiness, anonymous guards only; catalogue/availability intentionally skipped).
- Browser E2E: 5 passed, 7 skipped because staging-only OTP email suppression/capture was not confirmed. Do not call skipped transactional scenarios passed.
- Dependency scan, CodeQL Java/Kotlin + JS/TS, OWASP ZAP baseline, Docker image/build-context exclusion, complexity/source-size/duplication and synthetic-session preflight passed.
- Private Playwright report upload was skipped by workflow configuration.

New safeguards in this checkpoint: payment-record whole refunds are blocked when an item-level refund amount exists; buyer refund requests use the same guard; physical return quantities subtract pre-fulfilment unavailable quantities and use the same order-discount factor. This prevents cross-workflow duplicate refunds.

Still required: isolated Oracle V61 forward/rollback rehearsal; real buyer/seller synthetic end-to-end flow; independent two-seller IDOR and concurrency matrix; notification outbox delivery verification; bank/UPI reconciliation; accessibility/device and seller pilot. No deployment or migration has been performed. Keep PR #453 draft/unmerged.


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


## 30 November 2026 — seller form labels PR

- Active branch: `fix/seller-form-field-labels`, based on main `0f4ee75d5e78760c3f101cc5ba8ed25a3aca3822`.
- One consolidated PR covers visible labels for product add/edit, bill discount configuration and manual purchase-bill line entry; existing labelled controls across orders, refunds, returns, complaints, payments, address and inventory remain intact.
- Stock help explains physical quantity available to sell, zero means out of stock, and the currently selected packaging unit. It is associated with the stock input using `aria-describedby`.
- Added seller experience regression assertions. No backend/API/DTO/schema/migration/auth/payment/hosting/runtime topology change; no database or deployment operation.
- Next: inspect the final diff, run registered seller experience and complete frontend checks, then require exact-head GitHub CI. Manual accessibility/device checks remain open.


## 30 November 2026 — purchase bill OCR accuracy
- Active branch: feat/seller-purchase-bill-ocr-accuracy, based on main b69024ab9f808eb9356b6372bfe7e6870fdce436.
- Separate camera capture and existing image/PDF selection added to the seller purchase-bill workspace.
- OCR parsing requires a recognizable item table and quantity/rate/amount row structure; restaurant/POS receipts are classified and must not create inventory candidates.
- The sample sales receipt is covered through synthetic OCR text tests only; the original image is not committed.
- Seller API error handling parses common Spring error shapes and provides actionable fallback guidance, especially after server errors where save/post status must be checked before retrying.
- No database migration or live database operation is intended. Exact-head CI and manual staging validation remain pending.

## 30 November 2026 — PR1 G1 financial contract checkpoint

The approved workstream uses four PRs; PR1 covers G0–G3. G0 owner decisions are confirmed: current main `a5a39f4d0fe4a170e1564661286e3ea193c39668` is authoritative and post-order financial corrections are append-only linked adjustments/reversals/credits or correction documents. G1 contract and Java DTO/type drafts are documented in [Order Financial Contract](ORDER-FINANCIAL-CONTRACT.md). No runtime behavior, endpoint, migration or tax/fee activation is included. Stop after G1 verification and obtain approval before G2.

## 30 November 2026 — financial billing continuation after PR #469

- PR #469 financial contract merged as `b31e7b1eb4b03c6d093821743f6e93c0bb258d2f`; exact-head backend (505 tests), frontend, E2E/read-only smoke, security and Docker gates passed.
- User confirmed PR1/PR2 buyer and seller implementation already exists; continue with PR3 (G6+G7), not a repeat of PR1/PR2.
- Current PR3 branch: `feature/pr3-admin-reconciliation-invoice`. It adds admin-only seller/order reconciliation from immutable snapshot and ledger sources; selected-seller, selected-period read-only preview; seller-period idempotent statement issuance; PDF and outbox status endpoints; and an admin reconciliation workspace.
- Critical limitations retained: PDF is a commercial account statement, not a GST/tax invoice; no tax is calculated or activated; outbox events remain PENDING because no verified email worker/provider configuration exists; PENDING is not delivery confirmation. No Oracle migration or staging/production deployment is part of this branch.
- Verify all tests against the exact PR head. Keep tax and statutory invoice behavior disabled. Do not claim email delivery until a provider confirms success.


## 30 November 2026 — continue to PR4 after PR3 deployment

- PR3 (#470) merged to main as `db1d8ecdcc31cd10d8caa001024cdbd98010f4ed`; Render reports the deployment for that commit live. Exact merged-head backend/frontend/E2E, CodeQL, dependency, ZAP and Docker/source gates passed.
- PR4 branch is `feature/pr4-financial-reports-refunds-reversals`, implementing G8/G9: admin read-only financial report; proportional commission reversal on return and unavailable-item refunds; idempotent credit notes that restore previously allocated prepaid credit; credit-note-aware invoice balances and subsequent prepaid allocation.
- PR4 includes additive Flyway V68 for nullable admin-refund product commission basis. Historical admin refund rows remain NULL/unknown; new requests persist the admin-entered product-only basis excluding GST and delivery. V68 has not been applied to staging/production. No tax activation. Buyer direct payment model unchanged. Seller-reported external refunds are not described as independently verified. Buyer platform fee and delivery revenue recognition remain unresolved.
- Run full exact-head backend, frontend, browser E2E/read-only staging smoke, CodeQL, dependency, ZAP, Docker, complexity and source audit gates. Merge only after all required checks pass. Render should auto-deploy main after merge; verify live deployment by exact merge SHA.


- PR4 additional boundary: unavailable-item refund before commission accrual reduces the first commission basis; after accrual it appends a linked reversal. Percentage platform-fee basis is reduced only before charge accrual. No automatic post-accrual seller platform-fee reversal is implemented because V64 has no append-only reversal representation or approved policy; use admin invoice credit notes for already-billed corrections.


- PR4 adds V68 (additive, not applied to staging) to persist product-only commission refund basis for admin refunds. Processing a refund reverses already-accrued commission; processing before commission accrual reduces the later first accrual. Admin UI asks for product refund basis excluding GST/delivery; delivery/other-only refunds use zero.



## 1 December 2026 — financial PR1–PR4 and mobile UI documentation handoff

- Financial PRs are merged: #463 (V67 immutable snapshot foundation), #467 (buyer/seller financial summaries), #470 (admin reconciliation and seller commercial statement lifecycle), #471 (reports, refund commission reversals, credit notes/prepaid restoration). Merge SHAs are recorded in `docs/CURRENT-STATE.md`; that dated entry is the concise current checkpoint.
- V67/V68 source migrations are not proof of staging/production application. Verify isolated Oracle migration execution and sanitized deployed Flyway schema history before any migration claim.
- Seller Orders and shared financial breakdown responsive changes are in direct-main commits `ce56b30`, `77947f3`, `b735a80`. Admin seller-fee form seller-search/select/name population and mobile panel sizing are in `1b94925`, `0e4a143`. These were not PR merges.
- Admin fee form now searches the existing `GET /admin/seller-financial-reconciliation/sellers?q=` endpoint (admin-only, max 50 results), selects a returned seller, and displays the selected row's `STORE_NAME`, `OWNER_NAME`, `EMAIL`, and `SELLER_ID`. Fee submission remains tied to the selected seller ID. No backend endpoint/schema change was introduced for this UI work.
- Latest reported GitHub commit statuses for Vercel's six frontend projects failed with `build-rate-limit`. No successful Vercel deployment or real-device mobile verification is established. Resolve Vercel build quota, run lint/build and browser tests, then verify iOS Safari/Android at 320, 375, 390 and 430 CSS px.
- Preserve financial restrictions: buyer-to-seller product payment is direct; product GST is seller supply tax; KU commission and seller platform fees are separate; buyer platform fee/delivery revenue classification is unresolved; no tax/fee defaults activated; seller statement is not a GST invoice; invoice email outbox PENDING is not delivery.
- Next engineering action: resolve the Vercel rate limit, run exact-main frontend CI, test seller selection + fee save against staging admin API, then inspect Render/Vercel deployment by exact commit. Do not run V67/V68 on shared staging without explicit migration approval and backup/recovery verification.
