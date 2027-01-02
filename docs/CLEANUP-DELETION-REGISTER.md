# Cleanup deletion register

**Workstream:** Initial-codebase cleanup C1–C4  
**C1 branch:** `cleanup/c1-inventory-and-safe-removals`  
**Base SHA:** `b4f67e0f42dfd4aee6f85b08581a8c0acf0e7edc` (main, 7 December 2026)  
**Status:** C1 deletion register, source inventory, controller crosswalk and static audit guards are implemented in PR #505. Exact-head CI is required before merge; C3-only compatibility removals remain blocked until the approved fresh-schema baseline.  
**Rule:** A search hit is a lead, not proof. Update each row with the exact PR and commit that removes it. Do not remove C3-only compatibility behavior before the fresh-schema baseline lands.

## Classification

- **Remove now** — no live product, security, operational or test consumer remains; evidence is complete.
- **Remove with baseline (C3)** — behavior exists only to support historical records or data states and must be removed atomically with the new schema baseline.
- **Keep (reason)** — required current capability, security control, financial invariant or operational boundary.
- **Needs my decision** — evidence or a business/legal/operational decision is required before removal or behavior change.

## Register

| ID | Item | Classification | Evidence and references checked | Replacement / reason none is needed | Risk | PR / commit |
|---|---|---|---|---|---|---|
| C1-001 | Unused local-only seller registration hook/adapter and AppContext exposure (frontend only) | Remove now | Repository-wide `registerSeller` search found only `useSellerAdminOperations`, `sellerApi`, AppContext/contract and `moduleBoundaries.test.ts`; no portal/component caller. `SellerRegistrationWizard` uses OTP/contact verification plus `sellerOnboardingApi` shared application flows. | Removed the unused local registration hook, its legacy API method and unused AppContext contract exposure. Added a regression test for the canonical OTP-verified shared application flow. The backend 410 route is tracked separately as C1-021 and is not claimed removed by C1. | Low for unused frontend API; no buyer/seller onboarding capability removed. | C1 #505; commits `34fbf1a`, `def4b6f`, `1aab11c`, `df1ab1f`, `2827d28`, `90f73c7` |
| C1-021 | Disabled backend `POST /sellers/register` route, public security matcher and API reference | Remove now | Repository-wide code search at the C1 base found only the retired controller handler, the `SecurityConfig` public matcher, the unused frontend adapter (removed under C1-001), and the direct controller regression test. No portal caller or operational script consumes the route. The controller returned HTTP 410 and the canonical OTP-verified lead/application flow remains active. | Removed the HTTP 410 handler, removed its `permitAll` matcher, removed both API route-table entries and the public-onboarding listing, and removed the obsolete direct-handler test. Existing seller lead/contact OTP and seller application flows are unchanged. | Low: retired endpoint had no successful business behavior; removal also closes the unnecessary public matcher. | C1 #505; commits `d2a8bb2e13e2a3f1973885924bab7dfbb2473935`, `1c5b7932683faf55d117fda176d5064fad0ab4a5`, `6bb54bdd280626bf710c9ece8d785c6e7557063e`, `42e2b72ad7d9f215c0a16052f250213ae242be7c` |
| C1-002 | Browser profile/session cache and placeholder token storage in `src/auth/authSessionStorage.ts` | Remove with baseline (C3) | File and live consumers in `AuthSessionContext`, `useAuthBootstrap`, `useAuthOperations`, `useBuyerProfileOperations`, and module-boundary tests identified. Current bootstrap still reads the placeholder token and validates through `authApi.getMe`; cached profile is not an authorization source. | Replace with a minimal non-authoritative UI cache only if needed; server HttpOnly cookie remains authoritative. Remove old keys only with a coordinated bootstrap and onboarding change. | High: careless deletion can break login restoration, portal handoff, role selection or account isolation. | Pending |
| C1-003 | `secureApiFetch` transport | Keep (reason) | Installed by both `src/main.tsx` and `src/app/mountPortal.tsx`; implements HttpOnly-cookie session transport, CSRF bootstrap/header, device abuse-control identifier and coordinated refresh. The legacy bearer bridge inside it is separately classified for C3 removal. | Keep the cookie/CSRF/device/locking transport; remove only the bearer compatibility bridge in C3. | Critical if removed or weakened. | N/A |
| C1-004 | Email/phone profile resolution for unlinked legacy role profiles | Remove with baseline (C3) | `AuthProfileResolver`, `AuthService`, role resolver tests, E2E login workflow and historical lifecycle audits reference the behavior. Current implementation still permits fallback for null/blank USER_ID profiles. | Mandatory immutable USER_ID relationships plus baseline NOT NULL/FK/uniqueness constraints; convert fallback-acceptance tests to rejection tests. | Critical identity/account-crossing risk. Never remove before baseline and complete role creation/linking proof. | Pending |
| C1-005 | Delivery email fallback and pre-route/per-checkout payout compatibility | Remove with baseline (C3) | `DeliveryService`, `DeliveryTrackingService`, `DeliveryChargeAccountingService`, `SellerService` and focused tests have live references. Current route/charge logic must be traced to every writer and persisted snapshot. | Fresh baseline makes required user links, route snapshots and payout ledgers mandatory. Preserve rider-row locking and immutable payout facts. | Critical money, ownership and dispatch risk. | Pending |
| C1-006 | Legacy buyer address normalization and local-only address synchronization | Remove with baseline (C3) | `BuyerAddressService`, `AuthController`, `AuthService`, `useBuyerProfileOperations`, address entities and address tests have live references. The frontend currently retains old local addresses when server collection is empty. | Server-owned canonical address records and fresh onboarding; no local fallback unless a current offline product requirement is approved. | High: saved-address loss, wrong delivery destination and privacy risk. | Pending |
| C1-007 | Legacy Daily Help slot and historical record compatibility | Remove with baseline (C3) | `DailyHelpSchedulingService`, `DailyHelpService`, Daily Help scheduling/service tests and E2E workflow references found. Full method-level dependency and schema mapping remains to be completed. | Fresh Daily Help record model and mandatory user linkage; preserve current booking, provider availability, OTP and service lifecycle. | High: booking lifecycle and provider/customer ownership. | Pending |
| C1-008 | Pre-snapshot orders, pre-route delivery rows and historical financial fallbacks | Remove with baseline (C3) | References identified in `DeliveryService`, `SellerFinancialReportService`, `SellerCommercialLedgerService`, `AdminSellerFinancialReconciliationController` and finance tests/docs. Current docs confirm missing snapshots are diagnostic and not reconstructed. | Baseline requires immutable order-time financial snapshots, route and payout snapshots; reports become snapshot-only. | Critical financial correctness and audit risk. | Pending |
| C1-009 | Refund fallback reads from `ORDER_SELLER_PAYMENTS` | Remove with baseline (C3) | `AdminOrderController`, `SellerOrderAdjustmentService`, `SellerReturnService`, `SellerDirectPaymentService`, V49 and focused tests reference the table/workflow. The table still has current source consumers; not proven legacy-only. | Use only the approved canonical refund/payment lifecycle if all current workflows and idempotency/audit semantics are preserved. | Critical buyer refund and financial ledger risk. | Pending |
| C1-010 | Historical order/DTO aliases (`orderId` / `id`, product/address aliases) and `any` mappers | Needs my decision | `src/entities/orderMapping.ts`, `src/services/apiTypes.ts`, product/address mappers and tests are live consumers. Previous dependency matrix explicitly says these aliases remain until backend serializers and all consumers are compared. | Canonical typed DTOs only after backend serializer, all portal callers, test fixtures and API contract are reconciled. | High: buyer, seller and delivery display/order state regression. | Pending |
| C1-011 | Admin diagnostics, Flyway history and health endpoints | Needs my decision | `AdminDiagnosticsController`, `HealthController`, API docs, health probes, deployment guidance and operations scripts are known references. Exact route-by-route operational consumer matrix remains open. | Keep unless owner approves removal after CI/deploy/monitoring dependencies are proved absent. | High operational observability/readiness risk. | Pending |
| C1-012 | Flyway and migration history | Keep (reason) | `AGENTS.md`, Current State, Database reference, clean-start plan and schema ownership audit all identify Flyway as the schema authority. PR #483 proposed JPA-only creation and Flyway removal; it was closed as superseded on 8 December 2026. | Flyway remains authoritative. C3 adds a separate baseline location that existing Flyway environments do not discover. | Critical schema integrity and shared-environment risk. | N/A |
| C1-013 | Order financial snapshots, append-only adjustments, idempotency, locks and audit | Keep (reason) | Financial/order commerce, database, security docs and source services/tests identify these as current invariants. | No replacement; preserve exactly. | Critical financial integrity and concurrency risk. | N/A |
| C1-014 | Seller charge model and billing gates OFF / WARN_ONLY / ENFORCE | Keep (reason) | V76, seller credit policy controllers/services/tests, charge verification and PR #502/#504 implementation. | No replacement. Do not alter buyer-to-seller payment, tax treatment or fee rules. | Critical money/legal risk. | N/A |
| C1-015 | Delivery route and payout ledgers; separate return-pickup lifecycle | Keep (reason) | Route lifecycle audit, Delivery services/controllers, route migrations V70–V75 and concurrency tests. | No replacement. Operational route grouping must not merge commercial orders or financial ledgers. | Critical payout, dispatch and customer-isolation risk. | N/A |
| C1-016 | Historical PR1 labels in financial snapshot service Javadocs/comments | Remove now | Inspected all current source search hits for `PR1`; three are documentation-only comments in `SellerCommercialLedgerService`, `OrderFinancialReadService` and `OrderFinancialSnapshotCalculator`. The fourth hit is the persisted snapshot-version literal `'PR1'` in `OrderFinancialSnapshotService` and is explicitly retained. | Replaced comments with behavior-focused descriptions; no SQL, snapshot version values or fallback branches changed. | Low; comment-only changes. | C1 #505; commits `d2d13b4`, `c455324`, `0b9ef54`, `5e8027f` |
| C1-017 | Misleading `AuthPageV2Legacy` name for the live non-seller authentication implementation | Remove now | Repository search found the symbol only inside `AuthPageV2.tsx` and three focused assertions in `portalEntryPoints.test.ts`. The component is still the live buyer/delivery/Daily Help sign-in and OTP registration implementation; the exported `AuthPageV2` wrapper delegates to it. | Renamed the internal component and test variables to `AuthPageV2Content`; preserved authentication and registration behavior, OTP policy and seller wizard delegation. | Low; symbol/name-only change with focused regression tests. | C1 #505; commits `1e1814a`, `4e8f33d` |
| C1-018 | Unused local-only `registerBuyer` placeholder in `useAuthOperations` and AppContext | Remove now | Repository-wide `registerBuyer` search found only the hook, AppContext/contract and module-boundary test; no portal/component caller. The function only displays an informational toast and explicitly does not authenticate or create a buyer. `BuyerRegistrationPage` uses `registerUserWithOtp` after backend OTP verification. | Removed the unused placeholder and public context exposure; preserved the OTP-verified buyer registration flow and added a regression test. | Low; no current UI caller and no account/data creation behavior removed. | C1 #505; commits `34f4ae4`, `ee6765f`, `20baa02`, `1532ce6` |
| C1-019 | Legacy browser bearer-token migration bridge and `kurali_auth_token` session marker | Remove with baseline (C3) | `authSessionStorage`, `AuthSessionContext`, `useAuthBootstrap`, `authApi` and `secureApiFetch` still use the key as a legacy bearer credential or non-secret cookie-session marker. `secureApiFetch` also performs current cookie/CSRF/device-ID/refresh locking and must remain. Numerous domain APIs still read the key directly; a full cookie-only consumer migration and auth-flow regression inventory is required. | Remove the legacy token key and bearer bridge in a coordinated cookie-only migration; preserve HttpOnly cookies, CSRF, device abuse-control, refresh single-flight/cross-tab locking, MFA and fail-closed behavior. Rejection tests replace any legacy bearer-acceptance tests. | Critical identity/session risk; do not remove piecemeal. | Pending |
| C1-020 | Frontend seller/delivery profile fallback matching by email/phone | Remove with baseline (C3) | `useAuthOperations` selects local seller/delivery IDs by email/phone and `AppContext` resolves `currentSeller` by seller ID, then mutable email/phone. Current backend profile resolver still supports null/blank USER_ID legacy records. These UI fallbacks can disagree with immutable account ownership and must be reconciled with the authoritative profile model. | Make role-profile lookup depend only on immutable user/profile IDs after the baseline requires valid USER_ID links; preserve legitimate role discovery and multi-role registration flows. Convert fallback-acceptance tests to rejection tests. | Critical identity/account-isolation risk. | Pending |
| C4-001 | Three obsolete Oracle schema, demo seed and negotiation scripts | Remove now | Main 3772bde4 had no application, workflow or runbook consumers. Spring SQL init is disabled. See FRESH-ORACLE-SCHEMA-BOOTSTRAP.md for per-file evidence. | Flyway owns schema creation. Guard packaged SQL, profile overrides including dotted names, and historical CREATE ownership in CI. | Source only. Revert this change to restore files without executing them. Retain all tables pending isolated Oracle verification. | cleanup/c4-flyway-source-guard · local validation · PR pending |

## Source inventory checkpoint

### Endpoint inventory

- `docs/API.md` contains 210 route-table rows across its complete current content.
- Those rows break down by HTTP verb as GET 91, POST 94, PUT 17, PATCH 5 and DELETE 3.
- A row can document multiple paths, so 210 is a **documentation row count**, not an exact unique method/path count.
- The first controller route inventory section contains 82 rows; later source-refresh sections add routes, including seller billing, returns, privacy, admin diagnostics and V76 seller-credit routes.
- `docs/API.md` explicitly says it is not a complete OpenAPI export or runtime verification.
- The route manifest and method-level source inventory are guarded in CI. Route-level auth/role/test/consumer/OpenAPI traceability remains documented in the endpoint inventory as a review limitation; no additional route is classified as unused based on the static manifest alone.

### Backend and schema inventory

- The current C1 Git tree contains 41 production controllers, 49 DTO source files, 22 JPA entity files, 12 Java migrations and 52 SQL migrations (64 total through V76). These are source-tree counts, not live Oracle schema/history counts.
- The current Database reference describes Oracle + JPA + direct JDBC, with Flyway as migration authority. JPA-only table inference is insufficient.
- No live Oracle dictionary, Flyway history, null/duplicate identity count, backup/restore rehearsal or isolated-schema migration rehearsal has been performed by this C1 inventory.

### Frontend and dependency inventory

- The frontend currently has 18 named domain API modules, shared HTTP transport/configuration and shared wire DTOs, as recorded by API.md.
- `secureApiFetch` is actively installed by both main app entry points and is a security control.
- `authSessionStorage` is actively imported by authentication/profile operations and cannot be deleted as a file based on a search count.
- `useAuthBootstrap` remains a live hook and still validates the stored marker through the backend; its bearer/session transition requires coordinated auth design, not blind deletion.
- The old Buyer component re-export and shared DTO aliases require consumer-by-consumer proof before removal.

## Protected invariants

Do not remove, bypass or weaken:

- HttpOnly session cookies, CSRF protections, OTP expiry/hash/single-use/attempt limits, MFA/step-up checks, rate limits and role isolation.
- Immutable `USERS.USER_ID` precedence: a mutable email/phone match must never override a conflicting user ID.
- Immutable order-time financial snapshots and seller commercial terms.
- Append-only adjustments, reversals, credit notes and ledgers.
- Idempotency keys, transactional boundaries, row locking and concurrency protections.
- Audit trails and reason/evidence requirements.
- Seller charge components, seller credit policies and OFF / WARN_ONLY / ENFORCE billing gate modes.
- Delivery route, seller liability and rider payout ledgers.
- Buyer seller-direct payment semantics, refund workflow, and statements with tax `NOT_ASSESSED`.
- Daily Help booking/provider lifecycle and per-customer OTP isolation.
- All capabilities in the current UI parity matrix.

## C1 closeout status

- [x] Enumerate all 41 production controllers, 287 mapping declarations and 289 expanded method/path operations.
- [x] Persist and guard the 289-row route manifest against controller source drift.
- [x] Add the 41-controller consumer/security/test crosswalk and verify its operation counts against source.
- [x] Inventory all 18 frontend domain API modules; record controller-level frontend or operational ownership.
- [x] Record backend test and browser/E2E/workflow evidence, including explicit controller-test gaps.
- [x] Add static CI inventory for TypeScript AST `any`, exported declarations, source-comment markers, direct dependencies, environment/config keys and feature-flag candidates.
- [x] Remove proven unused local seller/buyer registration placeholders, misleading live auth component naming, PR-history-only comments and the disabled direct seller-registration route/public matcher/test/docs.
- [x] Preserve active seller onboarding, auth/session controls, admin/MFA, E2E token guards, privacy endpoints, health/readiness probes, Flyway, identity fallbacks, financial snapshots, ledgers, delivery route/payout and all C3-only compatibility paths.
- [ ] Execute all updated frontend/backend/security/E2E gates on the exact final PR head before merge.

### Metrics and evidence limitations

- Source-tree counts are 41 controllers, 49 DTO files, 22 JPA entity files, 18 frontend domain API modules, 217 backend production Java files, 209 frontend TypeScript/JavaScript files and 64 Flyway migration source files (12 Java + 52 SQL).
- The existing maintainability and complexity CI reports provide source-file/LOC, duplicate-block, large-file and TypeScript complexity measures; the five portal builds provide bundle sizes.
- The new static inventory emits exact TypeScript AST `any`, comment marker, direct-dependency import, export-declaration and configuration-key counts on each CI run. These counts must be copied from the exact-head run, not inferred from a prior SHA.
- A zero static import count is only a dependency review lead. The export counter is an inventory, not proof of unused exports. No package/export is automatically removed.
- The Git tree cannot establish the live Oracle table count, deployed Spring route registration, runtime/provider configuration, external consumers, production data quality, backup/restore status or actual hosting regions. No live Oracle query, reset, migration or deployment was performed by C1.
- Controller-level route crosswalks summarize module/security/test evidence. Method-specific DTO fields, permissions, ownership, transaction/idempotency behavior and assertion-level test coverage remain in their source/test files; missing direct controller tests are called out and are not treated as evidence of inactivity.
- All remaining 289 routes are retained. No further route is classified as unused without method-level negative evidence.

## Change log

| Date | PR | Commit | Change |
|---|---|---|---|
| 8 December 2026 | #505 (draft) | C1 branch | Removed the unused seller/buyer registration placeholders, renamed the live auth component, removed PR-history-only comments, retired the disabled direct seller-registration endpoint and public matcher, and added 41-controller / 287-mapping / 289-operation route-manifest and consumer-crosswalk guards plus static dependency/config/comment metrics. No database or financial behavior changed. |

### C4-002 · Read-only Flyway diagnostics · Validation in progress

Base #530 0d7410e0 and main 3772bde4 have identical history queries. #45 quotes the table only. Spring Boot 4.2.0 manages Flyway 12.11.0. Its Oracle adapter also quotes lowercase column names, including installed_rank. Repository configuration enables Flyway without table or schema overrides. FlywayRecoveryConfiguration recognizes the lowercase table. Keep #45 open pending replacement verification.

The existing admin GET uses owner metadata and fixed lowercase quoted or uppercase unquoted projections. It refuses ambiguous tables and mismatched session schemas. Only absence of both standard names in the owner's catalog yields NOT_FOUND. READ_FAILED includes access, metadata, connection or column errors without returning exception details. Custom schemas, renamed tables, synonyms and mixed-case layouts are outside this check. No changes to the ADMIN route guard, migration history, startup or DDL. Missing historical V13 is expected on a fresh installation and says nothing about V1 application.

Local fix/history-diagnostics validation: baseline failed the quoted fixture and two error distinctions. Seven Java checks passed using direct JDK 25/JUnit and synthetic H2 Oracle-mode owner catalog and context fixtures. Four frontend diagnostics tests, TypeScript and admin build passed with the existing bundle warning. Before release verify full CI and authenticated read-only diagnostics with actual Oracle schema, grants and driver mappings. Rollback is a code revert only.

C4-002 follow-up. Three previous service tests passed on 0d7410e0 and failed strict stubbing on 6ab35070. Added catalog fixtures and Spring data-access failures, SELECT-only verification and assertions for sanitized errors, counts, history flags and descriptions. All 10 focused Java and 4 frontend checks passed, plus TypeScript and admin build. Chromium at 390px with a synthetic hook passed all four reasons, legacy and unknown fallback, failed V13 and absent V13. Refresh was the only button. No live Oracle or full security-chain validation.
