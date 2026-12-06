# Workstream 0 — full source inventory and deletion-proof register

> **Historical evidence snapshot — not the current implementation reference.** This document records findings, test/deployment observations or component status at the baseline/date stated below. For current source behavior, use [Current State](CURRENT-STATE.md), [All Flows](ALL-FLOWS-END-TO-END.md), [API](API.md), [Database](DATABASE.md) and [Portal Functional Reference](PORTAL-FUNCTIONAL-REFERENCE.md). Revalidate any finding against current `main` before using it to change code. Historical CI/runtime results remain tied to their original commit and date.

**Baseline:** `main` at `27292fb4fee544561afbb10492de626383e642ef` (4 December 2026).  
**Status:** Initial cross-domain source audit; not a deletion authorization and not a complete zero-reference sign-off.  
**Purpose:** Establish the current implementation and its compatibility/dependency boundaries before any clean-start removal work.

## 1. Scope and evidence standard

This audit combines repository-tree inspection, targeted source inspection and repository-wide symbol searches. It covers the current frontend domain boundaries, backend identity/profile resolution, delivery and order lifecycle entry points, direct SQL usage, and Flyway/JPA ownership boundaries.

Evidence labels used below:

- **Confirmed** — directly observed in the named source at this baseline.
- **Candidate** — plausible simplification, but consumers or data dependencies are not yet proven absent.
- **Blocked** — must not be removed or changed until the listed evidence exists.

The repository currently contains 819 tracked tree entries, including 299 Java files, 247 TypeScript/TSX files, 32 JavaScript-family files, 52 SQL/XML files and 26 Markdown files. These are tree counts, not counts of active runtime components.

No application code, API, database, migration, secrets, runtime configuration or live data were changed by this audit.

## 2. Current system boundaries

| Layer | Current implementation | Evidence / consequence |
|---|---|---|
| Web application | React 19, TypeScript and Vite; Buyer, Seller, Delivery, Daily Help and Admin are role experiences in the shared application | `src/features/*`, route registry and `docs/CURRENT-STATE.md`; do not describe these as independently deployed microfrontends |
| API | Spring Boot modular monolith under `backend-java-spring` | Controllers/services/repositories are in one deployable backend; do not split services as part of cleanup |
| Persistence | Oracle with JPA entities plus direct JDBC SQL | `backend-java-spring/pom.xml`, entity package, `JdbcTemplate` call sites and `docs/DATABASE.md`; JPA annotations alone do not define the complete schema |
| Schema evolution | Flyway SQL and Java migrations | `spring-boot-starter-flyway`, `flyway-database-oracle`, `FlywayRecoveryConfiguration`, migration resources; migration history is operational state, not dead code |
| Hosting | Vercel web projects; Render backend | Current deployment evidence is separate from source inspection; this PR does not deploy |
| Integrations | Resend, MSG91, optional Google Cloud Vision, ClamAV, OpenStreetMap fallback and Google Routes when configured | Provider configuration/availability cannot be inferred from source alone |

## 3. Identity and profile compatibility register

| Domain | Confirmed current behavior | Candidate simplification | Required proof before removal |
|---|---|---|---|
| Delivery profile | `AuthProfileResolver.findDeliveryProfile` resolves by `USER_ID`, then permits email lookup only for a profile whose `USER_ID` is null/blank. `DeliveryService.findAgentForUser` is a delivery lookup boundary. | Remove email-only profile recovery and require immutable user linkage. | Inventory all delivery profile creation/admin/import/E2E paths; read-only Oracle counts of null `USER_ID`; duplicate email/profile classification; migration and recovery plan; tests proving old records are not orphaned. |
| Seller profile | `AuthProfileResolver.findSellerProfile` checks user ID, then email, then phone. | Require immutable user ID on every active seller profile. | Seller onboarding, approval, admin linking, E2E fixture and import flows; null/duplicate linkage inventory; explicit policy for legacy sellers. |
| Daily Help professional | `AuthProfileResolver.findProfessionalProfile` checks user ID, then phone. | Require immutable user ID. | Registration, admin creation/linking, phone changes and legacy provider records; read-only data inventory and regression tests. |
| Buyer order ownership | `OrderBuyerAccessPolicy.owns(order, user)` uses buyer user ID when present; only orders without an ID use normalized email fallback. The separate email overload still exists. | Remove email ownership for orders after historical orders are linked to stable user IDs. | Enumerate every caller of both overloads; inspect order creation/import/history paths; read-only count and classification of null `BUYER_USER_ID`; prove email reuse/account changes cannot transfer access. |
| User lookup | `UserRepository` exposes email, phone and email-or-phone lookup as well as immutable-ID lookup. | Do not classify email/phone lookup as obsolete: they may be login/registration identifiers. | Trace each call site by purpose (authentication vs ownership vs profile association); only remove a method when all callers and external contracts are proven absent. |

**Security rule:** an email/phone match must never override a conflicting immutable user ID. Do not weaken this rule to simplify legacy data.

## 4. Order, checkout and delivery lifecycle boundaries

### 4.1 Commercial order boundaries

- `OrderService.placeMultiSellerOrder` creates seller-owned child orders under one transaction and supports an idempotency key/request hash.
- Seller child orders remain separate records with their own seller, payment, financial snapshots, refund/return and lifecycle facts.
- `OrderBuyerAccessPolicy` protects buyer ownership; stable buyer IDs are authoritative when present.
- Store Pickup is explicitly distinguished from delivery and must never be assigned to a rider.
- Checkout group identity is used for multi-seller grouping, but a checkout group ID may also exist on a single-seller checkout. Consumers must not assume every group ID means multiple seller rows.
- Buyer grouped-order projections are frontend presentation models. They must not become the source of financial, ownership or lifecycle truth.

**Do not merge commercial orders or ledgers into a route/batch record.** Delivery route grouping is operational only.

### 4.2 Delivery state and API surface

Confirmed source entry points in `DeliveryController` and `DeliveryService`:

| Operation | Endpoint | Current boundary |
|---|---|---|
| Current profile | `GET /delivery/me` | Authenticated delivery-role profile |
| Availability | `PUT /delivery/me/availability` | Changes agent availability; does not release accepted orders |
| Available jobs | `GET /delivery/jobs/available` | Returns eligible available delivery jobs |
| Assigned jobs | `GET /delivery/jobs/mine` | Returns active orders assigned to the authenticated agent |
| Persisted route | `GET /delivery/route` | Returns authenticated agent's persisted route and ordered stops |
| Claim one order | `POST /delivery/jobs/{orderId}/claim` | Claims one buyer order |
| Claim checkout group | `POST /delivery/jobs/checkout/{checkoutGroupId}/claim` | Atomically claims seller children belonging to one checkout |
| Seller pickup | `POST /delivery/jobs/{orderId}/confirm-pickup` | Confirms one seller pickup stop |
| Resend handover OTP | `POST /delivery/jobs/{orderId}/resend-otp` | Guarded resend operation |
| Verify handover OTP | `POST /delivery/jobs/{orderId}/verify-otp` | Buyer handover completion boundary |

The persisted route is a projection over distinct commercial orders and stops. PR1 introduced agent-level serialization, configurable route capacity and route persistence; PR2 typed the client contract and aligned the route endpoint. The exact behavior and configuration remain governed by backend service checks, not frontend labels.

### 4.3 Lifecycle invariants to preserve

1. One checkout group represents one buyer checkout/delivery even when it has several seller child orders.
2. Seller pickup is confirmed per seller order/stop.
3. Checkout children retain their existing shared handover OTP semantics; unrelated independent buyer orders retain separate OTPs.
4. OTP is not exposed in general order lists, seller summaries, unclaimed job previews or logs; buyer handover visibility remains stage-gated.
5. Completing one independent buyer order must not complete another order on the same route.
6. Store Pickup never enters rider route capacity or claim APIs.
7. Payout and financial snapshots remain immutable once established; route membership must not recalculate a past order's financial facts.
8. Cancellation, reassignment, return pickup and failed delivery are separate lifecycle paths and need an explicit route-membership matrix before any cleanup.
9. Server-side ownership, authorization, transaction atomicity, idempotency and concurrency remain authoritative.

### 4.4 Remaining delivery lifecycle proof

The current delivery audit does not yet prove the complete interaction matrix for cancellation, reassignment, return pickup, partial checkout cancellation, payout reversal, stale route revisions and duplicate completion/retry. Trace every controller/service/repository writer and add synthetic integration tests before deleting or consolidating any of these paths.

## 5. Frontend API and DTO compatibility register

| Boundary | Confirmed current behavior | Disposition |
|---|---|---|
| `src/services/api.ts` | Explicitly documented backwards-compatible `bazaarApi` facade re-exporting auth, catalogue and buyer-order domain methods | **Candidate, not deletable.** Search every import and consumer, including tests and E2E; migrate all callers to domain APIs in a separate behavior-preserving change first. |
| `src/services/domains/*Api.ts` | Domain-specific clients coexist with the shared facade | Keep domain ownership. Inventory duplicate request/response types and endpoints before consolidating. |
| `src/entities/orderMapping.ts` | `BackendOrder` accepts both `orderId` and `id`, optional status/amount fields, `deliveryAgent: any`, and maps to the shared UI `Order` model | **Candidate compatibility mapper.** It has active consumers in buyer/delivery domains; do not delete until all consumers and backend DTO variants are enumerated and typed. |
| `src/services/domains/deliveryApi.ts` | Typed delivery DTOs are adapted into the shared order mapper for existing portal UI | PR2 intentionally retained this adapter. Replace only with a coordinated route/task view-model migration and parity tests. |
| `src/services/apiTypes.ts` | Shared wire types include alternative product names/prices/stock/image/featured fields | **Candidate response-shape compatibility.** Trace backend DTOs, catalogue consumers, saved lists, seller/admin screens and test fixtures before removing any field. |
| `src/entities/userProfile.ts` | Frontend profile includes optional email, phone, address and role-specific IDs; `mapServerUser` merges partial responses and preserves prior values for nullish fields | Not proven redundant. Trace bootstrap, auth refresh, address and multi-role flows; avoid deleting optional fields based on one response shape. |

Repository-wide code search confirmed multiple consumers for `mapBackendOrder`, `findByEmail`, `findByBuyerEmail`, `JdbcTemplate`, and `Legacy`-named code/comments. A symbol search result is a lead, not a complete call graph; deletion decisions require import/call-site inspection and tests.

## 6. Database and migration dependency boundaries

Confirmed:

- Backend uses Oracle, Spring Data JPA and direct `JdbcTemplate` SQL in application services/controllers.
- `FlywayRecoveryConfiguration` runs Flyway synchronously during startup and contains a narrowly scoped V30 recovery path. This is active startup behavior, not an unused migration runner.
- The backend Maven build includes Spring Boot Flyway and Oracle Flyway database support.
- `docs/DATABASE.md` explicitly warns that JPA mappings do not cover all SQL-created tables/columns and that direct SQL may access tables without entities.
- Current repository search found at least 69 Java files containing `JdbcTemplate`; this is a broad dependency surface, not 69 redundant services.
- The schema includes financial, billing, return/refund, privacy, audit, security, onboarding and E2E-control data beyond the core JPA entities.

### Required schema ownership matrix

Before a fresh-schema baseline or Flyway removal, produce a table for **every** database object with:
- object name and type;
- creating migration(s), including dynamic/conditional DDL;
- JPA entity mapping, if any;
- direct SQL read/write call sites;
- foreign keys, indexes, triggers, sequences, views and stored program units;
- runtime owner and retention/legal/security purpose;
- clean-schema disposition: JPA-owned, Oracle support object, retained Flyway object, or proven obsolete;
- test and verification evidence.

Applied migrations are immutable. Never rewrite applied history. V70/V71 are forward-only source migrations and are not authorized for execution by this audit. Do not run V13 or any reset utility.

## 7. Dead-code and configuration removal proof

No dead-code deletion is approved by this document. For every proposed removal, attach all of the following:

1. Repository-wide references (including dynamic imports, reflection, route strings, SQL strings, config keys, test fixtures and CI scripts).
2. Runtime registration points (Spring component scan, dependency injection, route registries, event listeners, schedulers and provider callbacks).
3. Database/migration references and any historical-data dependency.
4. Replacement owner and exact consumer migration.
5. Unit, integration, E2E and security regression evidence.
6. Build/static-analysis result on the exact commit.
7. Rollback or forward-recovery plan where persisted state or external providers are involved.

A zero-result text search is not sufficient where names are assembled dynamically or registered through configuration.

## 8. Prioritized findings and next implementation sequence

| Priority | Finding | Next action | Can remove now? |
|---|---|---|---|
| P0 | Identity fallback paths exist across seller, delivery, Daily Help and historical buyer orders | Build read-only identity linkage inventory and call-site matrix; add tests for conflicting IDs and legacy null IDs | No |
| P0 | Oracle schema is jointly owned by JPA, Flyway and direct SQL | Build migration-to-object-to-call-site reconciliation and isolated Oracle rehearsal plan | No |
| P1 | Delivery lifecycle includes separate checkout-group and independent-order paths plus returns/cancellations/reassignment | Complete lifecycle writer matrix and synthetic negative/idempotency/concurrency coverage | No |
| P1 | Shared frontend API facade and general order mapper remain compatibility boundaries | Produce import-level dependency graph and migrate consumers before removal | No |
| P1 | Product/catalogue DTOs carry multiple optional/alternate field names | Trace backend response DTOs and all Buyer/Seller/Admin consumers; classify canonical vs legacy aliases | No |
| P2 | Repeated JDBC configuration reads and broad query projections may add complexity | Profile actual call paths and query plans; consolidate only with measured equivalence | No |
| P2 | Unreferenced code/config/docs may exist | Static reference scan plus runtime-registration and migration proof | No |

### Workstream 0 completion gates

- [x] Establish current repository baseline and top-level technology boundaries.
- [x] Record the principal identity/profile compatibility fallbacks found in source.
- [x] Record order/checkout/delivery commercial and operational boundaries.
- [x] Record frontend facade and DTO compatibility candidates.
- [x] Record Flyway/JPA/direct-SQL schema ownership constraints.
- [ ] Complete import-level frontend dependency graph and canonical DTO matrix.
- [ ] Complete backend identity/profile call graph and read-only legacy-linkage counts.
- [ ] Complete delivery cancellation/reassignment/return/payout lifecycle writer matrix.
- [ ] Reconcile every migration object with all JDBC/ORM reads and writes.
- [ ] Produce a candidate-deletion manifest with zero-reference evidence for each item.
- [ ] Review all findings and approve the final Workstream 0 baseline before Workstreams 3–6 remove compatibility paths.

## 9. Safety boundaries

- This is a source audit, not a live runtime certification.
- No production or shared staging Oracle reads/writes were performed for this document.
- No migration was applied, no schema reset was run and no business data was changed.
- No code path, endpoint, DTO, configuration key, identity fallback, migration or provider integration was deleted.
- PR1/PR2 delivery implementation is documented as the current source baseline; this audit does not authorize changes to OTP, checkout, payment, payout, tax, seller ownership or order lifecycle semantics.


## 10. Follow-up dependency and lifecycle evidence (second pass)

This section records the additional call-site and lifecycle inspection completed after the initial audit. It narrows the next actions but does not authorize removal.

### 10.1 Shared API facade: actual live consumers

The repository code search for `bazaarApi` found the facade imported/used by these current source files:

| Consumer | Observed use | Migration owner |
|---|---|---|
| `src/context/useBackendSync.ts` | `checkHealth`, `getMyOrders`, `searchProducts` | `catalogApi` + `buyerOrdersApi` |
| `src/context/useAuthBootstrap.ts` | `getMe`, `redeemPortalHandoff`, `getRegisteredRoles` | `authApi` |
| `src/context/useAuthOperations.ts` | `logout` | `authApi` |
| `src/components/Auth/AuthPageV2.tsx` | Authentication calls through facade | `authApi` |
| `src/components/Auth/BuyerRegistrationPage.tsx` | Buyer registration/authentication calls | `authApi` |
| `src/components/Auth/SellerRegistrationWizard.tsx` | Seller registration/authentication calls | `authApi` |
| `src/components/Header.tsx` | Header authentication/role operations | `authApi` |
| `src/features/buyer-cart-checkout/ui/CheckoutModal.tsx` | Buyer checkout-facing facade calls | `buyerOrdersApi` or appropriate buyer domain API |
| `src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations.ts` | `placeOrder` plus delivery domain operations | `buyerOrdersApi` for order placement; `deliveryApi` already owns delivery actions |

Additional test references exist in `tests/portalEntryPoints.test.ts` and `tests/moduleBoundaries.test.ts`. The facade is therefore **not dead code**. A later facade retirement requires moving each listed consumer, preserving the exported `API_BASE_URL` and wire types or relocating those exports with all consumers updated, then removing the facade only after repository-wide import searches and tests pass.

### 10.2 Shared order mapper: confirmed direct consumers

Code search confirms direct use by:
- `src/services/domains/buyerOrdersApi.ts` for buyer order history.
- `src/services/domains/deliveryApi.ts` for available/assigned delivery job adaptation.
- `tests/moduleBoundaries.test.ts` asserts the shared mapper module remains exported.

The mapper is a live cross-domain adapter. The current evidence does not support deleting it. A future replacement should split buyer-order and delivery-task view models and prove field parity for every backend response shape before retiring the shared mapping.

### 10.3 Buyer cancellation semantics

Confirmed source path:
- `BuyerController` exposes `POST /buyers/orders/{orderId}/cancel` and delegates to `OrderService.cancelOrderForBuyer`.
- `OrderService.cancelOrderForBuyer` documents and implements cancellation of every seller child order in the buyer's checkout group as one inventory transaction.
- The service locks the checkout group in deterministic order to avoid deadlocks under concurrent cancellation.
- It is idempotent for a group whose children are already cancelled.
- It permits already-cancelled children while checking the remaining children.
- It rejects cancellation after seller fulfilment/delivery has started, rejects paid orders pending the refund workflow, rejects after delivery assignment, and rejects missing inventory-item state.
- It cancels eligible unpaid seller-direct payment state and updates order/fulfilment status to cancelled.

**Consequence:** do not simplify cancellation into a per-row status update or reuse it as a delivery route removal operation. Cancellation is a checkout-group transactional inventory/payment action. The full payment/refund and inventory restoration matrix still needs test-level review.

### 10.4 Return pickup is a distinct operational workflow

Confirmed source path:
- `SellerReturnController` exposes buyer return request and eligibility/history, seller decision/receipt/refund, and delivery-agent available/mine/claim/pickup/handover endpoints.
- `SellerReturnService.request` locks the commercial order, verifies buyer user ID, requires delivered/completed order status, blocks overlapping admin or seller refund records, checks category/product return policy and time window, subtracts unavailable and previously returned quantities, calculates a net refund amount from the stored order/item amounts and discounts, and inserts a dedicated `SELLER_RETURN_CASES` record plus event.
- `V51__seller_item_returns_and_agent_pickup.sql` creates `SELLER_RETURN_CASES` and `SELLER_RETURN_EVENTS`, with FKs to orders, order items, sellers and delivery agents, plus buyer/seller/agent/event indexes.
- `SellerReturnService` has separate `claim`, `pickup` and `handover` operations for a return case; it is not the same as forward delivery pickup or buyer handover OTP.

**Consequence:** return pickup must remain separate from the forward delivery route and its OTP semantics. Return records, seller receipt, original payment mode, refund reference and event history are financially material.

### 10.5 Forward-delivery lifecycle writer map — partial

| Concern | Source entry point found | Current evidence | Remaining proof |
|---|---|---|---|
| Single-order claim | `DeliveryService.claim` | Agent lock is acquired before claim; capacity and route refresh checks are present in the service | Inspect every failure/rollback branch and test duplicate/concurrent claims |
| Checkout-group claim | `DeliveryService.claimCheckoutGroup` | Separate operation exists for atomic seller-child group claim | Complete all-or-none rollback and cross-agent concurrency tests |
| Seller pickup | `DeliveryService.confirmSellerPickup` | Agent lock and route-stop refresh occur | Enumerate pickup status transitions and duplicate confirmation behavior |
| Buyer handover | `DeliveryService.verifyDeliveryOtp` | Authenticated agent lock precedes OTP verification | Enumerate final status writes, checkout group completion and retry/idempotency branches |
| Buyer cancellation | `OrderService.cancelOrderForBuyer` | Checkout group inventory/payment transaction; explicitly blocks cancellation after assignment | Prove no stale route/stop can remain after all allowed cancellation paths |
| Return claim/pickup/handover | `SellerReturnService.claim/pickup/handover` | Separate return-case state and event path | Enumerate exact status transitions, idempotency and invalid-reference handling |
| Agent reassignment | No dedicated `reassignDelivery` symbol was returned by the targeted code search | Not established by the search; this is not proof that no admin assignment path exists | Trace all writes to `ORDERS.DELIVERY_AGENT_ID`, admin controllers/services, SQL strings and migrations |
| Failed delivery / route removal | Not established by this targeted pass | No safe deletion conclusion | Trace status writers and route refresh/rebuild logic, including stale route revision handling |

### 10.6 What can be retired based on this pass?

No production code, API, DTO or schema object has a defensible deletion proof yet.

The facade has known consumers; the mapper has active consumers; buyer cancellation and return pickup are active, distinct business workflows; and direct SQL remains a broad persistence boundary. The next work should be evidence collection and tests, not speculative removal.

## 11. Updated Workstream 0 completion gates

- [x] Establish current repository baseline and top-level technology boundaries.
- [x] Record principal identity/profile compatibility fallbacks.
- [x] Record order/checkout/delivery commercial and operational boundaries.
- [x] Record frontend facade and DTO compatibility candidates.
- [x] Record Flyway/JPA/direct-SQL schema ownership constraints.
- [x] Identify current `bazaarApi` facade consumer files from repository code search.
- [x] Confirm active `mapBackendOrder` consumers.
- [x] Trace buyer cancellation entry point and checkout-group transaction semantics.
- [x] Confirm return pickup is a separate case/event workflow with its own migration objects.
- [ ] Complete import-level frontend dependency graph and canonical DTO matrix, including all facade method exports and API wire aliases.
- [ ] Complete backend identity/profile call graph and read-only legacy-linkage counts.
- [ ] Complete all writes to `ORDERS.DELIVERY_AGENT_ID` and the forward-delivery/failed-delivery route-state matrix.
- [ ] Complete delivery cancellation/reassignment/return/payout lifecycle writer matrix with negative, idempotency and concurrency tests.
- [ ] Reconcile every migration object with all JDBC/ORM reads and writes.
- [ ] Produce a candidate-deletion manifest with zero-reference evidence for each item.
- [ ] Review all findings and approve the final Workstream 0 baseline before Workstreams 3–6 remove compatibility paths.


### 10.7 Administrative cancellation is a separate writer

A second cancellation writer exists in `AdminOrderController` at `POST /admin/orders/{orderId}/cancel`. It:
- requires root-admin access;
- locks the checkout group (or the individual order when no group ID exists);
- allows only pre-fulfilment states (`PLACED` or `ACCEPTED_BY_SELLER`), COD and unpaid orders;
- rejects any order with a delivery agent or combined-delivery batch;
- restores inventory under product-row locks;
- writes admin audit/order events and queues customer notices.

This is not identical to the buyer cancellation path. Any consolidation must preserve the distinct authorization, payment, fulfilment, inventory-lock and audit/notification rules. The admin order details PATCH also changes buyer contact/address fields; this does not establish that immutable buyer ownership IDs should be rewritten.

### 10.8 Identity tests already present — gaps remain

Confirmed tests in the current main source:
- `OrderBuyerAccessPolicyTest` covers stable-ID mismatch despite matching email, stable-ID match despite changed email, legacy no-ID email fallback, and case-insensitive email ownership.
- `AuthProfileResolverTest` covers linked seller precedence, delivery email fallback only to an unlinked legacy profile, and rejection when the authenticated account has no stable ID.
- `DeliveryServiceTest` covers linked delivery profile precedence, conflicting delivery profile user ID rejection, verified-email fallback to an unlinked legacy profile, and rejection of phone-only authorization.

These tests establish important security behavior and must not be weakened. They do **not** prove that all legacy records have been linked. Additional profile tests are still needed for seller email/phone fallbacks, Daily Help professional user-ID/phone fallback, delivery profile duplication, and database-level null/duplicate linkage counts. No live Oracle data was queried.



### 10.9 Forward delivery assignment and profile resolution: additional call graph

Further targeted source inspection found:

- The only confirmed Java writes assigning a forward-delivery order to an agent are in `DeliveryService.claim` and `DeliveryService.claimCheckoutGroup`, where `order.setDeliveryAgent(authenticatedAgent)` is followed by the `ASSIGNED_TO_DELIVERY` status and route refresh.
- `OrderRepository.findByDeliveryAgent_AgentId` is used by `DeliveryService` for active-job and route projections, and by `DeliveryTrackingService` to determine whether an agent has an active delivery.
- `DeliveryTrackingService` saves delivery-agent location/tracking state, but the inspected call sites do not assign an order to a different agent.
- `AdminController` lists, approves and rejects delivery-agent profiles. The inspected controller does not expose an order-to-agent reassignment action.
- `AdminOrderController` cancellation checks reject orders that already have a delivery agent or combined-delivery batch.
- Frontend `setDeliveryAgent` references appear in legacy context/mock synchronization modules; they are not evidence of a backend reassignment API.

This narrows the current assignment write surface to the two claim methods in `DeliveryService`. It is still a source-level search, not a formal proof against dynamically constructed SQL or external database writers. Before changing assignment semantics, inspect all SQL/migration writers for `ORDERS.DELIVERY_AGENT_ID`, route rebuilds and operational admin scripts.

### 10.10 Auth profile resolver call sites

Repository search confirms `AuthService` uses:
- `AuthProfileResolver.findSellerProfile` to resolve seller status/profile;
- `AuthProfileResolver.findDeliveryProfile` and `deliveryProfileExists` to resolve delivery role/status;
- `AuthProfileResolver.findProfessionalProfile` to resolve Daily Help professional status.

These helpers therefore affect login/role discovery and authorization, not just a UI convenience lookup. Removing fallback behavior can change which roles a user is offered and whether a pending/active profile is recognized. Any change must cover login, role registration, portal handoff, role selection, seller approval and Daily Help provider entry.

### 10.11 Cancellation and return workflow distinction matrix

| Workflow | Owner | Scope | Financial/inventory effect | Delivery relationship |
|---|---|---|---|---|
| Buyer cancellation | `OrderService.cancelOrderForBuyer` | Whole checkout group | Restores inventory and cancels eligible unpaid seller-direct payment state; paid orders require refund workflow | Blocked after assignment/fulfilment starts |
| Admin cancellation | `AdminOrderController.cancel` | Whole checkout group or standalone order | Restores inventory under product locks; emits audit/event/customer notice; COD unpaid only | Rejects assigned or batched orders |
| Seller return request | `SellerReturnService.request` | Item and requested quantity within one delivered seller order | Creates return case and computes refund amount after discounts/adjustments | May enter separate return-agent pickup lifecycle |
| Return-agent claim/pickup/handover | `SellerReturnService.claim/pickup/handover` | One return case | Records return logistics and references; seller receipt/refund remains separate | Not a forward-delivery route or buyer handover OTP |

The table is a boundary summary, not a substitute for the detailed state-transition tests. In particular, do not treat the absence of an explicit reassignment endpoint as proof that cancellation/route membership cannot be altered through administrative SQL or an operational process.



## 12. Flyway migration source inventory — first-pass object catalogue

The recursive repository tree contains **59 migration source files**: 47 SQL resource migrations and 12 Java migrations. The following catalogue was built by fetching and scanning migration source files for DDL. It is a source-level inventory, not the final schema ownership matrix: conditional/dynamic DDL, object renames, constraints and pre-existing objects require full migration review and JDBC call-site reconciliation.

| Migration family | Objects / changes identified in migration source | Domain boundary |
|---|---|---|
| V14–V15 (Java) | `NEGOTIATION_CHATS`, `CHAT_MESSAGES`; E2E run tagging/indexing for `ORDERS`, `DAILY_HELP_BOOKINGS`, `NEGOTIATION_CHATS`, `USER_SESSIONS` | Bargaining/chat and synthetic-test isolation |
| V16–V18 (Java) | User-link columns/indexes for `SELLERS`, `DELIVERY_AGENTS`, `DAILY_HELP_PROFESSIONALS`; admin account audit; seller/rider availability changes | Identity, authorization and profile lifecycle |
| V19–V21 (Java) | Multi-seller delivery/order fields and `DELIVERY_CONFIGURATION`; pickup fulfilment and rider payout snapshots; configurable OTP resend timeout | Checkout, delivery configuration and payout snapshots |
| V22 (Java) | Bargain lifecycle/status indexing and `BARGAIN_NOTIFICATIONS` | Negotiation and notifications |
| V22.1–V26 | `SELLER_DOCUMENTS`, `SELLER_SERVICE_AREA_CONFIG`, `SELLER_SERVICE_AREA_CONFIG_HISTORY`, `SELLER_REGISTRATION_DRAFTS`; document quarantine fields | Seller onboarding, service areas and compliance |
| V27–V30 | `SELLER_ONBOARDING_LEADS`, lead notes/audit, `SELLER_REGISTRATION_OTP_CONFIG`, configuration audit; `AUTH_OTPS` type allowance | Seller lead management and OTP configuration |
| V31–V36 | `AUTH_PORTAL_HANDOFFS`; E2E fixture tags/indexes; `API_RATE_LIMIT_BUCKETS`; one-default-address constraint; session active-role field; `E2E_CLEANUP_MUTEX` | Auth handoff, API protection, addresses and test isolation |
| V37–V38 | `SELLER_APPLICATIONS`, application documents and audit; seller/application linking | Shared seller application lifecycle |
| V39 | `ADMIN_ORDER_EVENTS`, `ADMIN_ORDER_NOTES`, `ADMIN_ORDER_REFUNDS`, `ADMIN_ORDER_NOTICE_OUTBOX` | Admin order operations, refunds and notices |
| V40 | `KU_PRIVACY_REQUESTS`, `KU_PRIVACY_NOTICE_ACKS`, `KU_COMPLIANCE_CONFIG`, `KU_SECURITY_AUDIT_EVENTS` | Privacy and compliance |
| V41–V48 | Partner ward numbers; session token hashing; `SECURITY_AUDIT_EVENTS`; `ADMIN_MFA_FACTORS`, `ADMIN_MFA_RECOVERY_CODES`; session idle/absolute expiry; Daily Help completion OTP/override; buyer delivery ETA configuration | Security, admin MFA, Daily Help and delivery ETA |
| V49–V50 | `SELLER_PAYMENT_DESTINATIONS`, `ORDER_SELLER_PAYMENTS`, `SELLER_PAYMENT_AUDIT`, `ORDER_ISSUES`, `BUYER_CHECKOUT_IDEMPOTENCY`; order payment-status extension | Seller-direct payments, checkout idempotency and order issues |
| V51–V53 | `SELLER_RETURN_CASES`, `SELLER_RETURN_EVENTS`, `KU_RETURN_POLICIES`, `KU_RETURN_POLICY_EVENTS`; returnability overrides/defaults | Item returns and return-agent pickup |
| V54–V57 | `SELLER_PURCHASE_INVOICES`, invoice items, `SELLER_COMMERCIAL_TERMS`, `SELLER_COMMISSION_LEDGER`, subscription invoices, prepaid top-up proofs, billing payment instructions/adjustments/credit notes/tax profiles/campaigns, AI usage ledger, billing notice outbox; effective-dated commercial terms and malware scan configuration | Seller commercial plans, billing, ledger and document scanning |
| V58–V62 | `ORDER_ISSUES`, `ORDER_ISSUE_MESSAGES`, `ORDER_ISSUE_AUDIT`; seller complaint suspension and SLA reminder idempotency; seller order adjustment batches/items/events; complaint policy audit | Complaints, SLA, suspension and item availability/refund |
| V63–V66 | `SELLER_PREPAID_TOPUPS`, `SELLER_PREPAID_LEDGER`; `SELLER_PLATFORM_FEE_RULES`, `SELLER_ORDER_CHARGES`; seller billing invoices/lines/allocations and related completion objects | Seller wallet, order charges and billing |
| V67–V69 | `GST_TAX_RULES`, `KU_FINANCIAL_TAX_PROFILE`, `BUYER_PLATFORM_FEE_RULES`, `DELIVERY_FINANCIAL_CLASSIFICATION`, `ORDER_FINANCIAL_SNAPSHOTS`, `ORDER_FINANCIAL_COMPONENTS`, seller tax profile versions, financial configuration audit, billing debit notes and invoice tax components | Financial snapshots, taxes, fees, refunds and invoices |
| V70–V71 | Delivery configuration capacity fields; `DELIVERY_ROUTES`, `DELIVERY_ROUTE_ORDERS`, `DELIVERY_ROUTE_STOPS` and supporting indexes | Configurable delivery capacity and persisted route projection |

### 12.1 Interpretation limits

- The catalogue names objects directly found in DDL patterns; it does not claim each object is newly created in that migration. Several migrations alter existing tables or add indexes/constraints.
- Some Java migrations construct SQL dynamically. The full Java source must be reviewed to identify all affected columns and constraints.
- The SQL scanner can encounter false positives from dynamic SQL tokens (for example a parsed token such as `TO` in V30); these are not treated as object names without manual validation.
- Migration presence does not prove a migration has been applied in any environment.
- No Oracle schema history, object catalogue, row count or business data was queried as part of this source inventory.

### 12.2 High-risk object families requiring explicit ownership sign-off

1. **Order and checkout:** `ORDERS`, `ORDER_ITEMS`, checkout idempotency, payment and order issue/refund tables.
2. **Identity/security:** `USERS`, `USER_SESSIONS`, `AUTH_OTPS`, role-profile links, portal handoffs, MFA and security audit tables.
3. **Delivery:** `DELIVERY_AGENTS`, `DELIVERY_CONFIGURATION`, route/order/stop tables, rider payout snapshots and return-agent assignment.
4. **Seller financials:** commercial terms, commission ledger, prepaid wallet, platform fee rules, order charge snapshots, billing invoices/allocations/debit notes and tax profile versions.
5. **Privacy/compliance:** privacy requests/acknowledgements, compliance configuration, seller documents, malware quarantine and audit trails.
6. **Operational/test controls:** E2E run tags, cleanup mutex, API rate limit buckets and notice outboxes.

Each family must be reconciled to JPA mappings, SQL read/write call sites, indexes/constraints, operational retention and tests before a clean-start baseline is approved.

### 12.3 Updated migration inventory gates

- [x] Enumerate all 59 migration source paths from the repository tree.
- [x] Fetch and scan SQL/Java migration source for first-pass DDL object families.
- [x] Identify major financial, identity, security, delivery, return, privacy and E2E object families.
- [ ] Review every Java migration's full dynamic SQL and exact column/constraint changes.
- [ ] Review every SQL migration in full and validate all object names, constraints, indexes and conditional DDL.
- [ ] Link each table/column/index to every JPA entity and direct SQL read/write call site.
- [ ] Confirm actual applied versions and schema objects through an approved read-only Oracle verification session.
- [ ] Complete the isolated clean-schema rehearsal without using a shared or production database.
