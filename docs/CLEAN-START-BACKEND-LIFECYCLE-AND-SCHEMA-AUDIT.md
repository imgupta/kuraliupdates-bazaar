# Backend lifecycle and schema ownership audit

> **Historical evidence snapshot — not the current implementation reference.** This document records findings, test/deployment observations or component status at the baseline/date stated below. For current source behavior, use [Current State](CURRENT-STATE.md), [All Flows](ALL-FLOWS-END-TO-END.md), [API](API.md), [Database](DATABASE.md) and [Portal Functional Reference](PORTAL-FUNCTIONAL-REFERENCE.md). Revalidate any finding against current `main` before using it to change code. Historical CI/runtime results remain tied to their original commit and date.

**Baseline:** `main` after PR #496 squash merge, commit `a5b5d12e840d642f1c6bfbea8ce43548e749ea45`; backend lifecycle source inspected at this baseline is unchanged by PR #496.  
**Scope:** Authenticated role-profile resolution, forward-delivery assignment and route lifecycle, order cancellation writers, and Flyway/JPA/JDBC ownership.  
**Evidence type:** Static source review plus existing/new unit-test coverage. No live Oracle schema or data was queried.

## 1. Executive result

- **Identity resolution:** Hardened in this PR. Stable `USERS.USER_ID` is authoritative. Email/phone fallbacks can now resolve only legacy profiles whose `USER_ID` is null or blank; an existing profile linked to another account cannot be reached through a mutable contact match.
- **Forward delivery assignment:** Two entity assignment writers were found in `DeliveryService.claim` and `DeliveryService.claimCheckoutGroup`. Both are transactional and enforce authenticated-agent ownership, active/available state, locking, readiness and capacity before assignment.
- **Route lifecycle:** Seller pickup and buyer handover are distinct state transitions. Route projections are refreshed after assignment and pickup. Buyer handover is order-locked and prevents repeat completion.
- **Cancellation:** Buyer and root-admin cancellation remain separate writers with different authorization and transaction rules. Neither is an agent reassignment mechanism.
- **Schema:** The repository source inventory covers 59 migration files (V14–V71, including V22.1). The existing Workstream 0 audit catalogs the major object families. This PR adds a lifecycle-to-schema ownership crosswalk and explicit verification limits.
- **Operational proof still requiring access:** actual applied Flyway version, deployed Oracle object/constraint state, legacy profile linkage counts, and dynamic SQL/external writers cannot be established without an approved read-only environment review. No such access was attempted.

## 2. Authenticated role-profile resolution

### Before this PR

`AuthProfileResolver` used:
- Seller: user ID, then email, then phone, without checking whether a contact-matched profile was already linked to a different user.
- Delivery: stable user ID, then email only when the matched delivery profile had no user ID.
- Daily Help professional: user ID, then phone without checking whether a phone-matched profile was already linked to a different user.

The seller and Daily Help fallbacks could therefore cross an account boundary when a contact value matched a profile already linked to another account.

### New rule

| Role profile | Primary lookup | Legacy fallback | Rejected case |
|---|---|---|---|
| Seller | `findByUserId(authenticatedUserId)` | Email, then phone; accept only null/blank profile `USER_ID` | Contact matches a profile linked to a different user |
| Delivery agent | `findByUserId(authenticatedUserId)` | Email; accept only null/blank profile `USER_ID` | No stable authenticated user ID or contact match linked to another user |
| Daily Help professional | `findByUserId(authenticatedUserId)` | Phone; accept only null/blank profile `USER_ID` | No stable authenticated user ID or phone match linked to another user |

All three resolvers now require a nonblank authenticated user ID before attempting either the primary or legacy lookup. This prevents a contact-only identity from being used as an authorization key. The legacy fallback remains available for an unlinked profile so existing records can continue to be discovered while a controlled linking process is completed.

### Regression coverage

`AuthProfileResolverTest` now covers:
- linked seller precedence over contact matches;
- seller email/phone matches linked to another user being rejected;
- seller contact fallback to an unlinked legacy profile;
- seller lookup rejection when the authenticated account has no stable user ID;
- delivery email fallback only to an unlinked legacy profile;
- delivery lookup rejection without a stable user ID;
- Daily Help phone fallback to an unlinked legacy profile;
- Daily Help phone match linked to another user being rejected;
- Daily Help lookup rejection without a stable user ID.

**Operational follow-up:** query null/blank and duplicate profile linkage counts only through an approved read-only Oracle session before planning any backfill. This PR does not infer data cleanliness from source tests.

## 3. Forward-delivery assignment writer map

### Assignment writers

| Writer | Scope | Locks and guards | Writes and side effects |
|---|---|---|---|
| `DeliveryService.claim(orderId, agentId, user)` | One seller order | Resolve agent from authenticated user; require active and available; supplied agent ID must equal authenticated profile; lock agent; pessimistically lock order; reject STORE_PICKUP and any status other than READY_FOR_PICKUP; enforce route capacity | Assign agent, set ASSIGNED_TO_DELIVERY, clear combined batch ID, snapshot rider payout if absent, save order, refresh active route |
| `DeliveryService.claimCheckoutGroup(checkoutGroupId, agentId, user)` | Every seller child in one checkout group | Same identity/active/available/self-ID/agent-lock guards; require batch feature enabled; pessimistically lock checkout group; require at least two children; enforce configured seller limit; reject STORE_PICKUP, non-ready or already assigned children; require verified road route within configured max; enforce capacity | Assign every child to the same agent, set ASSIGNED_TO_DELIVERY, shared OTP and combined batch ID, store route/payout snapshot on group, save all children, refresh active route |

The two assignment methods are `@Transactional`. Group assignment uses a single locked checkout-group read and `saveAll`; a failure before persistence prevents a partial group claim. Existing `DeliveryServiceTest` coverage exercises successful single and grouped claims, agent-ID spoof rejection, capacity and route constraints.

### Repository lock boundary

`OrderRepository` exposes:
- `findLockedByOrderId` — pessimistic write lock for single-order operations;
- `findLockedByCheckoutGroupId` — pessimistic write lock over all seller children ordered by placement time;
- `findLockedForDeliveryVerification` — pessimistic write lock for delivery OTP completion.

The route projection is stored separately in `DELIVERY_ROUTES`, `DELIVERY_ROUTE_ORDERS`, and `DELIVERY_ROUTE_STOPS` (V71). It is refreshed after claim and pickup; route reads join the persisted route projection back to `ORDERS`.

### Other inspected writers

- `AdminOrderController.cancel` cancels eligible unassigned orders; it does not assign or reassign an agent.
- `AdminOrderController.updateItems` rejects orders already assigned to a delivery agent or combined batch.
- The inspected `AdminOrderController` has no `setDeliveryAgent` assignment writer.
- Repository method `findByDeliveryAgent_AgentId` is a read path, not an assignment writer.

This is a Java entity-writer map, not proof against dynamic SQL, database triggers, operator scripts or external integrations. Search/review those before changing assignment semantics.

## 4. Delivery state transitions

| Transition | Service method | Required state/ownership | Persistence and route behavior |
|---|---|---|---|
| Ready → Assigned | `claim` / `claimCheckoutGroup` | Authenticated active/available agent; ready and unassigned delivery order(s); capacity and route checks | Save one order or all checkout children; refresh active route |
| Assigned → Picked up | `confirmSellerPickup` | Authenticated agent must own assignment; status must be ASSIGNED_TO_DELIVERY or already PICKED_UP | Set PICKED_UP and PICKED_UP_BY_RIDER; save; refresh route stop and active route |
| Picked up → Delivered | `verifyDeliveryOtp` | Four-digit OTP; authenticated agent owns order; order must be PICKED_UP; OTP must match; order lock serializes replay | Complete only one order for separate-job claim; complete all children only when a valid combined claim has all children picked up and same agent/OTP; set delivered/payment state; persist; accrue seller commission after delivery/payment finality; calculate/credit rider payout |
| Assigned → OTP resend | `resendDeliveryOtp` | Authenticated assigned agent and eligible order state | Rotate OTP for one order or the complete combined group; save affected order(s) |

The completion path rejects already-delivered orders and rejects buyer handover before seller pickup. Combined delivery cannot complete until every child in the batch is picked up. A separate-job fallback completes only the individual order, even when the checkout has multiple seller children.

**Financial boundary:** rider payout snapshots are captured at claim; COD payment is marked paid on successful handover; seller commission accrual occurs after final delivery/payment state. Do not move commission accrual to claim or pickup.

## 5. Cancellation and returns are separate workflows

| Workflow | Owner | Scope and authorization | Financial/inventory behavior | Delivery boundary |
|---|---|---|---|---|
| Buyer cancellation | `OrderService.cancelOrderForBuyer` | Authenticated buyer; checkout group | Whole checkout group, inventory restoration and eligible unpaid seller-direct payment cancellation; paid orders require refund workflow | Rejected after assignment/fulfilment begins |
| Admin cancellation | `AdminOrderController.cancel` | Root admin; locked checkout group or standalone order | Pre-fulfilment COD/unpaid restrictions, inventory row locks, audit/events/customer notices | Rejects orders already assigned or batched |
| Seller item return | `SellerReturnService.request` | Buyer ownership, delivered order, return policy/time/quantity checks | Creates return case/events and calculates net refundable amount | Separate return pickup lifecycle |
| Return-agent pickup/handover | `SellerReturnService.claim/pickup/handover` | Return-case assignment and event state | Return receipt/refund references and event trail | Not forward delivery, not buyer delivery OTP |

Buyer and admin cancellation must not be merged without preserving their distinct authorization, payment, fulfilment, inventory and audit semantics. Return pickup must not be folded into forward delivery routing.

## 6. Flyway migration and persistence ownership crosswalk

The tracked migration source inventory contains 59 files: SQL and Java migrations spanning V14 through V71, including V22.1. The first-pass object catalogue is retained in `docs/CLEAN-START-WORKSTREAM-0-AUDIT.md`. This table maps the principal families to current domain ownership; it does not claim that every column has been exhaustively reconciled to every SQL statement.

| Migration family | Main objects / concerns | Runtime owner(s) | Required invariant |
|---|---|---|---|
| V14–V15 | Negotiation chat/messages; E2E run tagging and cleanup | Negotiation services; E2E support | Test fixtures must remain run-scoped |
| V16–V18 | User links for sellers/delivery/Daily Help; admin account controls; availability | Auth/profile resolver, seller/delivery services | Stable user linkage and profile authorization |
| V19–V21 | Multi-seller checkout/delivery, pickup fulfilment, rider payout snapshots, OTP resend timeout | OrderService, DeliveryService, delivery configuration | Checkout-group atomicity and payout snapshot stability |
| V22–V22.1 | Bargain lifecycle/notifications; seller compliance/document foundation | Negotiation and seller onboarding | Accepted offer applies to the order, not catalogue price; document controls remain quarantined |
| V23–V30 | Seller service areas/history, registration drafts/leads, OTP config/audit and OTP type allowance | Seller onboarding/admin configuration/AuthService | Service-area and OTP policy remain audited/configurable |
| V31–V38 | Portal handoffs, E2E fixture tags, rate limits, default address, active role, cleanup mutex, seller applications/linking | Auth/session, address, seller application and E2E services | Session and role ownership; serialized cleanup |
| V39–V48 | Admin order events/notes/refunds/outbox; privacy/compliance; session token hashing/MFA/expiry; Daily Help completion OTP; buyer delivery ETA | Admin order, security/auth, Daily Help and buyer delivery configuration | Auditability, secret-at-rest handling and configured operational policy |
| V49–V53 | Seller-direct payment state/audit, item returns/events and return policies | Buyer payment/order, seller return and return-agent services | Payment/refund state and return logistics remain separate |
| V54–V57 | Seller invoices/commercial terms/commission ledger/subscriptions/top-ups/tax profiles/AI usage and malware scanning | Seller billing/commercial ledger and document scanning | Effective-dated terms, idempotent ledger and document quarantine |
| V58–V62 | Order issues/messages/audit, seller suspension/SLA, item unavailability/refunds and policy audit | Order complaints, seller operations and admin | Complaint SLA and item-level refund/audit rules |
| V63–V66 | Seller prepaid wallet/ledger, platform fee rules/order snapshots, billing invoices/allocations/completion | Seller wallet, checkout financial snapshots and billing | Immutable order charge snapshots and ledger/invoice reconciliation |
| V67–V69 | Financial snapshots/components, tax rules/profiles, commission refund basis, financial config audit and invoice tax components | Order financial snapshot, tax, billing and admin refund | Historical order financial values must not be recomputed from current config |
| V70–V71 | Delivery capacity and persisted routes/stops | DeliveryConfigurationService and DeliveryService | Route projection must be refreshed consistently with order assignment/pickup |

### Persistence boundaries

- `OrderEntity` and `OrderRepository` provide JPA order reads/writes and pessimistic locks.
- `DeliveryService` also uses `JdbcTemplate` for delivery configuration and persisted route tables; route persistence is therefore not represented solely by JPA entities.
- `AdminOrderController` mixes JPA order/product writes with direct JDBC audit, refund and notice-outbox operations.
- Flyway source presence does not prove a migration was applied in a given environment.
- A schema-object catalogue is not complete until every migration DDL/DML change is reconciled with JPA mappings, JDBC SQL call sites, indexes, constraints, triggers and operational writers.

## 7. Reproducible source inventory

`scripts/audit-schema-ownership.mjs` enumerates tracked SQL/Java migration files, extracts literal table references from DDL/DML patterns, and reports matching JPA `@Table` mappings and runtime JDBC SQL references. The CI `--check` mode guards the migration version span, key order/route objects, and route-table references in `DeliveryService`. Run without `--check` to print the full lexical inventory. It reports false-positive and dynamic-SQL limitations rather than treating name matches as a full semantic schema proof.

## 8. Verification gates and explicit limitations

- [x] Enumerate the 59 migration source paths and principal V14–V71 object families.
- [x] Map the Java order-agent assignment writers and the relevant pessimistic-lock repository methods.
- [x] Add a reproducible lexical migration/runtime ownership inventory and CI guard for key order/route objects.
- [x] Distinguish buyer/admin cancellation from forward delivery and return pickup.
- [x] Harden seller and Daily Help contact fallback against cross-account profile resolution; add focused tests.
- [x] Preserve delivery-agent legacy fallback only for unlinked profiles.
- [ ] Reconcile every SQL/Java migration statement to all JPA and JDBC reads/writes, including dynamic SQL and constraints.
- [ ] Verify applied Flyway versions and deployed Oracle objects through an approved read-only connection.
- [ ] Obtain approved read-only counts for null/blank and duplicate `USER_ID` links before planning any legacy-profile backfill.
- [ ] Review database triggers, scheduled jobs, operational scripts and external writers for `ORDERS.DELIVERY_AGENT_ID` and route tables.
- [ ] Complete isolated clean-schema rehearsal before any future schema consolidation.

No Oracle query, migration execution, reset, production/staging data access, or deployment is included in this PR.
