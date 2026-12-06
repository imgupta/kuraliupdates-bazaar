# Clean-start simplification and loophole-removal plan

**Status (6 December 2026):** Delivery route foundation PRs #490 and #491, delivery lifecycle/concurrency PR #498, and schema ownership/compatibility PR #499 are merged. V70/V71 and the route lifecycle are present in current source. No Oracle clean-schema rehearsal, live migration-history inspection or database reset has been performed. Remaining clean-start evidence gates are listed in the current-state section below. No database reset or deployment is authorized by this plan.ndation PRs #490 and #491 are merged. Completion hardening is tracked in PR #498. V70/V71 are present in source but no Oracle rehearsal or application has been performed. The full clean-start/schema-proof work is being consolidated into the second completion PR. No database reset or deployment is authorized by this plan.
**Planning assumption:** Owner intends to clean the target database and recreate users, sellers, products and operational data from scratch. This is not authorization to delete or reset any database.

## 1. Objective

Reduce the codebase to the smallest clear implementation of the product we intend to operate. Remove obsolete branches, compatibility paths, duplicate workflows and unused abstractions instead of carrying them forward for old data or old UI consumers.

The clean-start work must deliver:
- One authoritative model for each business workflow.
- One active persisted route per delivery agent, containing multiple compatible buyer orders.
- Atomic checkout consolidation plus configurable route batching of compatible independent buyer orders.
- Server-enforced ownership, concurrency and lifecycle rules.
- A fresh database schema/data strategy that does not depend on legacy records.
- Fewer API shapes, frontend adapters, fallback branches, configuration reads and duplicate tests.

**Non-goals:** microservice extraction, speculative redesign, changing the business model, weakening authentication/authorization, removing financial/audit records that are legally or operationally required, or deleting data before the final schema and reset target are approved.

## 2. Source-backed findings and loopholes

### 2.1 Delivery-agent concurrency and batching — confirmed gap

Current source inspected:
- `DeliveryService.availableJobs()` lists unassigned `READY_FOR_PICKUP` seller orders but does not first check whether the authenticated agent already has an active assignment.
- `DeliveryService.claim()` locks the requested order and checks that it is ready/unassigned, but does not check for another active task already assigned to the same agent.
- `DeliveryService.claimCheckoutGroup()` locks the checkout's seller orders and validates readiness/route limits, but also does not check whether the agent already has an active task.
- `OrderRepository` has order-level and checkout-group locks, but no explicit agent-level lock to serialize two claims for different orders by the same agent.
- Therefore two concurrent requests for different ready orders can both pass separate order locks. The service does not currently enforce the business invariant “one active delivery task per agent”.

### 2.2 Delivery workflow complexity and legacy paths — confirmed

- A normal order is claimed via `POST /delivery/jobs/{orderId}/claim`.
- A combined checkout is claimed separately via `POST /delivery/jobs/checkout/{checkoutGroupId}/claim`.
- Combined delivery assigns the same agent and OTP to all seller child orders and uses `combinedDeliveryBatchId`.
- Pickup is confirmed separately for each seller order; buyer handover OTP verification is a separate operation.
- `findAgentForUser()` still contains an email-based compatibility fallback for delivery profiles whose `USER_ID` is empty. With a clean user/profile rebuild, this should be removed and a direct immutable `USER_ID` relationship required.
- Combined route claiming still calculates a route at claim time if the checkout did not persist a positive route snapshot. This legacy fallback should be removed once fresh checkout creation guarantees a validated route snapshot.
- The current available-job projection is seller-order oriented; a multi-seller checkout can therefore be represented as several rows even though the claim operation is one combined batch. The new API/UI should expose one route card with buyer orders and seller pickup stops nested under it.

### 2.3 Other verified simplification opportunities

- `availableJobs()` queries ready orders and then fetches each checkout group inside stream filters. This creates repeated group reads and should become one repository-backed task query/projection.
- Delivery configuration is read through repeated raw SQL calls during claim. Load and validate a single typed configuration object once per transaction.
- The frontend delivery API uses `any`, maps order DTOs through the general order mapper and returns booleans for claim failures, losing server error details. Replace with typed task DTOs and explicit errors.
- Delivery profile lookup includes a legacy email fallback and tests specifically preserving it.
- `OrderRepository` exposes broad order reads; delivery eligibility should be expressed in narrowly scoped repository methods rather than loading all ready orders and filtering in Java.

These are targeted simplification opportunities, not a claim that every compatibility adapter or duplicate file in the repository has already been exhaustively identified. The implementation audit must find all consumers before deleting a path.

## 3. Target delivery business rules

### 3.1 Configurable multi-order delivery (Swiggy/Zomato-style)

The intended model is **one active route/batch per agent, containing multiple compatible orders**, not one order per agent. The agent may accept another order while already delivering, but only when the new order can safely be added to the existing route and all admin-configured limits remain satisfied.

A delivery task/batch is a route owned by one agent. It can contain:
- One standalone buyer order.
- Multiple seller sub-orders from the same checkout.
- Multiple independent buyer orders accepted sequentially, when they are geographically compatible with the agent's current route.

Each buyer order remains its own commercial order with its own items, buyer, payment, delivery OTP and completion state. The delivery batch is the operational grouping for the agent's route; it must not merge customer orders, invoices, payments or financial ledgers.

Admin must be able to configure at least:
- Multi-order batching enabled/disabled.
- Maximum active buyer orders per agent (initial recommended default: 3; admin editable).
- Maximum total seller pickup stops (initial recommended default: 4; admin editable).
- Maximum route distance for the batch (initial recommended default: 8 km; admin editable).
- Maximum additional detour/distance or percentage beyond the agent's current route (initial recommended default: 2 km; admin editable).
- Maximum delivery time window/delivery-age difference between orders (admin editable; prevents adding an order that would make an earlier order late).
- Whether independent orders from different checkouts may be combined (enabled by policy; default enabled only when route and timing checks pass).
- Whether an agent may accept another order while carrying an active route (master switch).

The defaults above are proposals for first configuration, not values to hardcode. Admin settings are authoritative and must be validated server-side. If batching is disabled, an agent may hold only one buyer order at a time, while seller sub-orders within that same checkout may still be represented as one checkout delivery if the business chooses to keep checkout consolidation enabled.

**Accepting an additional order while en route:**
1. Agent has an active route with one or more accepted orders.
2. Backend evaluates the candidate against the current route, pickup/delivery coordinates, stop count, route distance/detour and promised delivery windows.
3. If all limits pass, backend atomically adds the order to the agent's existing batch and returns the updated ordered stop list.
4. If any limit fails, reject the addition with a clear reason; do not disturb the active batch.
5. The agent must never be allowed to self-assign an order that violates admin settings, even if the UI incorrectly displays an Accept button.

A candidate may be accepted only if it can be inserted into the route without breaching the maximum active order count, stop count, distance/detour and delivery-time constraints. Route compatibility must be calculated from verified road-route data, not straight-line distance alone. If route data is unavailable, do not add the candidate to an active batch.

### 3.2 Batch membership, lifecycle and customer isolation

- A batch has one agent, one route plan and multiple independently identifiable buyer orders.
- One checkout containing multiple seller sub-orders should be treated as one buyer delivery/order for the active-order count, while its seller pickups count toward pickup-stop limits.
- Independent checkouts may be combined only when admin enables it and the route/time policy passes.
- Each buyer order keeps its own delivery OTP. Do not reuse one OTP across unrelated customers/orders.
- Each seller pickup stop is individually confirmed. The batch remains active until all required pickups and buyer handovers are completed or explicitly cancelled/released.
- Completing one buyer order marks only that order delivered and releases its order slot. The route/batch remains active while other orders are outstanding.
- The agent can accept another compatible order into the active route after one order completes, subject to the same capacity and route checks.
- Cancellation, failed delivery, return pickup or reassignment must update batch membership, route and payout exactly once, without accidentally releasing other active orders.
- Store Pickup orders are never eligible for delivery batches.

### 3.3 Atomicity and concurrency

The batch capacity and route policy must be enforced by the backend, not just by hiding buttons:
- Lock the authenticated delivery-agent row before checking active batch capacity or modifying its route. This serializes concurrent claims for different orders by the same agent.
- Lock candidate order rows in deterministic order and revalidate readiness, fulfilment mode, ownership and assignment before adding them.
- For an initial checkout claim, validate and assign all seller sub-orders atomically or assign none.
- For adding an independent order to an active route, add the order and update the batch route in one transaction or do neither.
- Ensure two simultaneous requests cannot exceed the configured maximum order/stop count or route limit.
- Ensure two agents racing for the same order result in exactly one successful assignment.
- Keep a consistent batch version/route revision so stale app screens cannot overwrite newer stop lists.
- Return a conflict response with a clear reason such as “Your route is at capacity” or “This order is outside your current route”.
- Database constraints or a dedicated active-batch record should prevent multiple active route records per agent while allowing multiple active orders within that one batch.

### 3.4 Simplified delivery lifecycle

Use a batch-level route lifecycle and per-order delivery lifecycle rather than forcing every order to share one status:

**Batch:** `OPEN → IN_PROGRESS → COMPLETED` (plus explicit `CANCELLED` / `RELEASED` transitions).

**Each buyer order:** `READY_FOR_PICKUP → ASSIGNED → PICKED_UP → OUT_FOR_DELIVERY → DELIVERED` (plus explicit failure/cancellation/return transitions where supported).

- `OPEN`: agent has accepted the first order and the route can accept more orders within policy.
- `IN_PROGRESS`: pickups/deliveries have started; compatible orders may still be added if admin permits and constraints pass.
- `COMPLETED`: all orders in the batch are delivered or otherwise explicitly resolved.
- Seller pickup confirmations remain per stop.
- Buyer handover OTP is verified separately for each buyer order; completing one order must not complete the others.
- Cancellation/release is an explicit, authorized transition with inventory, payout, refund and buyer/seller notifications handled exactly once.

Keep seller-specific order status, payment/refund facts and independent buyer order records. Simplify the agent experience around one route with multiple orders, without collapsing distinct customers' order lifecycles.

### 3.5 Simplified delivery-agent experience

One delivery workspace with three sections:
1. **Available orders:** show eligible single orders and consolidated same-checkout orders; for agents already on a route, show only candidates that backend confirms can be added to that route. Show pickup/delivery stops, approximate route addition, promised time and payout.
2. **My active route:** one route card with multiple orders, ordered seller pickup/customer delivery stops, navigation and per-order actions. Show remaining capacity and why a candidate cannot be added.
3. **Completed:** completed orders and earnings summary, with batch/route grouping for history.

Agent actions:
- Accept first order to open a route.
- Accept another compatible order to add it to the existing route.
- Confirm each seller pickup.
- Deliver each buyer order using that order's own OTP.
- See route and capacity refresh after every accept, pickup, delivery or cancellation.

Do not expose separate claim buttons for seller child orders within the same checkout. Avoid duplicate batch and child-order action paths. Keep online/offline as a simple accepting-jobs switch; going offline must not cancel or release existing orders. Critical claim/add/deliver failures must show the server's reason rather than silently returning false.

### 3.6 Admin controls and operational safeguards

Admin delivery configuration must have validated bounds and safe defaults:
- Enable/disable multi-order batching.
- Maximum active buyer orders per agent.
- Maximum seller pickup stops per batch.
- Maximum total route distance.
- Maximum additional route detour when adding an order.
- Maximum allowed delivery-window difference / estimated completion time.
- Enable/disable combining unrelated checkouts.
- Enable/disable accepting additional orders after the route has started.

Admin changes apply to **new order additions**. Do not silently invalidate or drop orders already accepted. If a setting is reduced below an agent's current batch size, allow the current batch to finish but reject further additions until it is within the new limits. Every setting change should be audited with actor, timestamp and previous/new values.

## 4. Clean-start simplification across the codebase

### 4.1 Identity and role relationships
- Make every role profile link directly to one `USERS.USER_ID`.
- Remove email/phone-based profile matching and fallback linking.
- Remove legacy role migration and account-merge code that exists only to support old records, after confirming no current workflow requires it.
- Keep OTP/session security, role authorization, account ownership, admin MFA and audit controls.

### 4.2 Catalogue and marketplace
- Remove compatibility mapping for obsolete product/category/status shapes after identifying every live API/UI consumer.
- Use one canonical product DTO and one canonical seller/product relationship.
- Create all products and seller inventory from the clean catalogue flow; no legacy product repair or auto-migration.
- Keep stock validation, seller ownership, price validation, order-time price/fee snapshots and transaction boundaries.

### 4.3 Orders, checkout and finance
- Keep one canonical order creation path and one explicit seller-suborder/checkout-group model.
- Remove duplicate frontend grouping/adaptation code once all screens use the canonical typed order/task contracts.
- Preserve immutable order financial snapshots, seller-direct payment state, refund/return audit trails, idempotency and server-owned totals.
- Do not simplify by deriving historical order values from current product prices or current seller fee settings.
- Remove legacy fallback calculations only after fresh checkout guarantees required snapshots.

### 4.4 Frontend and API
- Remove old compatibility re-exports, duplicate API clients, unused hooks/components and `any`-based mappers where the new canonical modules cover all consumers.
- Replace generic catch-and-return-empty/false patterns for critical mutations with typed errors surfaced to the user.
- Keep one typed API client per domain and one source of truth for each state transition.
- Do not keep obsolete routes or DTO aliases solely for old clients; update all portal callers together.

### 4.5 Backend
- Remove dead services, duplicate business rules, unused entity fields, fallback branches and redundant configuration paths after reference search and test coverage.
- Prefer domain-specific repository queries over loading broad datasets and filtering in service code.
- Keep transactional boundaries explicit and short; use database locks for race-sensitive claims, stock and booking operations.
- Avoid introducing abstractions/interfaces that have only one implementation and no meaningful boundary.
- Keep authentication, authorization, ownership checks, rate limits, audit controls, financial invariants and operational health checks.

## 5. Database clean-start strategy

**No reset or destructive SQL is authorized by this plan.**

1. Inventory every Flyway SQL/Java migration, entity, JDBC table, repository query, constraint and seed/configuration dependency.
2. Define the final target schema from current intended functionality, not from historical table-by-table accumulation.
3. Identify obsolete tables/columns/indexes and prove no current code path reads or writes them.
4. Produce a clean-schema baseline for a brand-new empty schema. Do not rewrite migrations already applied to any existing environment.
5. Keep a separate forward-migration path for any environment that is not actually empty or whose Flyway history must be retained.
6. Validate the clean baseline by creating a fresh isolated Oracle schema, starting the app, running Flyway, and executing all functional tests.
7. Seed only required platform configuration and the minimum admin bootstrap identity. Create buyer/seller/delivery users and products through their intended onboarding/admin workflows.
8. Back up and verify the exact target database/schema before any reset. Confirm environment, schema owner, database identity, restore point and recovery owner.
9. Execute a reset only after explicit approval of the exact target and reset script. Verify tables, constraints, sequences, Flyway history and empty business-data counts afterward.

Do not use the existing destructive V13 migration as the reset mechanism. Do not run broad deletes against a shared or ambiguous Oracle target. Keep audit/security/configuration records only where required by the final schema and operational/legal policy.

## 6. Implementation sequence

| Workstream | Scope | Completion criteria |
|---|---|---|
| 0. Full source inventory | Build dependency map for legacy fallbacks, compatibility exports, duplicate DTOs, unused code, migration dependencies and all delivery state transitions. | Every proposed deletion has zero live references or an explicit replacement; no guessed cleanup. |
| 1. Delivery invariant | Agent-row lock, active-task query, agent-row lock, configurable active-order/stop capacity, route-compatible add-to-batch guard and route-level availability projection. | Unit, integration and concurrency tests prove no second task can be claimed. |
| 2. Delivery UX/API | Typed task DTO, one route card with multiple buyer orders, compatible-order add-to-route flow, per-order OTP completion. | Single and batch tasks work on mobile and desktop; no child-level duplicate claim actions. |
| 3. Order/checkout simplification | One canonical checkout/order projection; remove obsolete compatibility adapters and fallback calculations. | Buyer, Seller and Delivery all consume the same typed order/task contract; financial invariants unchanged. |
| 4. Identity/catalogue cleanup | Remove legacy identity matching and old product/user compatibility code; establish clean onboarding/catalogue. | All profiles link by immutable user ID; new user/product creation works end-to-end. |
| 5. Dead-code removal | Delete unreferenced code, tests, feature flags, config aliases and docs; simplify service/repository boundaries. | Build, static analysis and test coverage prove no dangling imports/routes/SQL/config references. |
| 6. Fresh-schema baseline | Build and validate clean Oracle schema baseline and minimum seeds. | Empty-schema boot, migrations, constraints, onboarding, checkout and delivery tests pass. |
| 7. Reset rehearsal and launch gate | Rehearse on isolated schema, backup/restore, verify counts and smoke all roles. | Explicit owner approval before any actual target reset; post-reset smoke and monitoring pass. |

Prefer one PR per independently testable workstream, but combine tightly coupled backend/frontend changes where they must land atomically. Do not create a giant PR that mixes schema reset, business logic and UI changes without clear rollback boundaries.

## 7. Delivery acceptance matrix

| Scenario | Expected result |
|---|---|
| Agent has no active task; one ready single order | Single task is visible and claim succeeds. |
| Agent has no active task; all children in one checkout are ready and route-valid | One consolidated task card is visible; one claim assigns every child atomically. |
| Agent has active route and candidate fits every configured limit | Accepted into the existing route. |
| Agent has active route and candidate exceeds distance/detour/time/capacity | Rejected with a clear reason; existing route unchanged. |
| Agent is at configured order or stop capacity | Further order additions are rejected. |
| Agent accepts two candidates concurrently near capacity | Backend serializes requests; neither can cause configured capacity to be exceeded. |
| Two agents claim the same order/batch concurrently | Exactly one succeeds. |
| One child in a batch is not ready, assigned, cancelled or Store Pickup | Entire batch is unavailable/rejected; no partial assignment. |
| Route cannot be verified or exceeds configured limit | Batch is not offered/claimed; no silent fallback route. |
| Agent goes offline while task is active | Assignment remains; task can still be completed. No new task can be claimed. |
| Multiple buyer orders in one route | Each order's pickup, OTP and delivery completion is tracked independently; batch remains active until all are resolved. |
| Buyer OTP invalid or expired | Task remains active; no order is marked delivered. |
| Valid buyer OTP for one order in a multi-order route | Only that buyer order becomes delivered; its capacity is released while remaining route orders stay active. |
| Retry/double-submit of claim or completion | Idempotent result or conflict; no duplicate assignment, payout or state transition. |

## 8. Security and business rules that must not be removed

- Authentication, role checks, seller/buyer/agent ownership and admin MFA.
- Server-side stock, price, service-area and route validation.
- Transactional stock reservation/release and order state invariants.
- OTP hashing, expiry, attempt limits, resend throttling and one-time use.
- Financial snapshots, ledger, refund/return evidence and audit trail.
- Idempotency and concurrency protection for all money/stock/assignment mutations.
- Security headers, CSRF/session controls, rate limiting and secret isolation.
- Database backups, restore procedure, migration integrity and readiness checks.

“Clean code” means removing obsolete complexity, not removing controls that prevent fraud, data corruption or inconsistent money movement.

## 9. Decisions to confirm before implementation

1. **Batching defaults:** the proposed initial defaults are 3 active buyer orders, 4 seller pickup stops, 8 km total route and 2 km additional detour. These must be editable in Admin, not hardcoded. Confirm or change the defaults before implementation.
2. **Unrelated checkouts:** plan allows combining independent buyer orders when the admin switch is enabled and route/time checks pass. Confirm whether this should be enabled at launch.
3. **OTP and pickup:** recommended separate pickup confirmation per seller stop and separate buyer OTP per buyer order. Confirm if desired.
4. **Return pickups:** recommended to count return pickup work against route capacity where it uses the same agent.
5. **Database target:** which exact Oracle schema/environment is to be rebuilt? No destructive action until identified and explicitly approved.

## 10. Definition of done

- The new source has no compatibility behavior kept solely for old users, products or old API consumers.
- One delivery agent owns at most one active route/batch; that route may contain multiple buyer orders within admin-configured order, stop, distance, detour and timing limits, including under concurrent requests.
- A multi-seller checkout is represented as one buyer delivery with seller pickup stops; compatible independent buyer orders may be added to the same route when admin policy permits.
- All critical delivery states and money/stock mutations are server-authoritative, atomic and tested.
- Fresh Oracle schema creation and application boot work from an empty schema.
- Buyer, Seller, Delivery, Daily Help and Admin critical journeys pass on the fresh schema.
- Dead code, unused config and obsolete docs are removed or updated with evidence.
- Actual database reset is performed only after target identity, backup and explicit approval are confirmed.


## 9. Delivery route foundation status (6 December 2026)

The delivery route foundation is merged:

- PR #490 merged as commit `130dda02b5173d9e25042f8a3dff8101580556d5`.
- PR #491 merged as commit `d6256f0c537d1adedd6ad115aced468498eea9e6`.
- PR #490 provides agent-row locking, route capacity configuration, persisted route headers/order links/stops, route revision and road-route/detour/ETA compatibility checks.
- PR #491 aligns the typed delivery route contract, API URL and rider portal route projection.
- PR #498 is the current completion-hardening PR. It adds rider-row locking before delivery OTP resend and a lock-order regression test.

Known boundaries carried forward:
- Return pickup remains a separate `SellerReturnService` lifecycle and is not part of forward-delivery route batching.
- Buyer/Admin cancellation continues to reject orders already assigned to a rider; no reassignment workflow is inferred or introduced.
- Route stop ordering remains deterministic, not continuously navigation-optimized.
- ETA compatibility is an estimate check, not a promised SLA.
- V70/V71 are not proven applied to Oracle. No Oracle rehearsal, migration execution, reset or deployment has been performed.

## 10. Clean-start/schema proof decision

- Keep Flyway as the sole schema migration authority for the current application. The application currently has `spring.jpa.hibernate.ddl-auto=none`, Flyway SQL/Java migrations, Oracle-specific DDL and direct JDBC consumers.
- Do not remove Flyway or switch to a JPA-only schema rebuild until every migration, JPA mapping, JDBC/native SQL call site, trigger, sequence, function-based index, view and required seed has been reconciled and an isolated Oracle clean-schema rehearsal has passed.
- PR #483 is an unfinished proposal based on an earlier main revision. Its proposed destructive reset utility and JPA-only/Flyway-removal direction are not approved for merge as-is. Reuse only individually reviewed, read-only inventory material where appropriate.
- The current schema ownership CI script is a lexical inventory, not proof of live Oracle state. It is being strengthened to guard unique/versioned migrations, Flyway enablement, disabled Hibernate DDL generation and absence of a destructive reset utility.
- Read-only live Oracle dictionary inspection, null/duplicate profile linkage counts, backup/restore rehearsal and actual migration application remain separate operational gates. No live database access or mutation is part of these PRs.

## 11. Definition of done for the two completion PRs

1. PR #498 closes confirmed forward-delivery correctness and API/portal gaps with focused regression coverage.
2. The second PR completes the cross-domain source inventory, removes only compatibility paths proven to have no required consumers, strengthens migration/schema ownership checks and provides a clean-schema rehearsal package while retaining Flyway.
3. All tests pass on exact PR heads. No schema reset, live data mutation, migration application or deployment occurs without separate explicit approval.


## 10. Current implementation reconciliation (6 December 2026)

- PR #498 merged as `6e3cd2dc5fcfb155dd5717a06f72e35322554a4f`; current main includes rider-first lock ordering for delivery mutations, persisted route lifecycle, dispatchable-ready projections, independent-order completion and separate return pickup handling.
- PR #499 merged as `54f1759003ffefe81627e7da8193e73dbf3d4d7c`; Flyway remains authoritative, Hibernate schema generation remains disabled/validate-only in checked-in config, and migration version uniqueness/versioned-file/schema ownership guardrails are present.
- V70 configurable route capacity and V71 persisted delivery routes are present in source. Their presence does not prove application in any Oracle environment.
- Remaining proof work is operational: approved read-only target identity and `flyway_schema_history`, complete Oracle object/constraint parity, legacy identity/snapshot coverage counts, disposable-schema migration rehearsal, backup/restore evidence and hosted provider/runtime checks.
- Do not run destructive reset utilities or remove compatibility fallbacks until explicit approval, consumer/data proof and safe rollback conditions exist.
