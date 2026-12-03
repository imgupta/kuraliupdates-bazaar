# Clean-start simplification and loophole-removal plan

**Status:** Proposed implementation plan — documentation only. No application code, schema, data or deployment has been changed.
**Planning assumption:** Owner intends to clean the target database and recreate users, sellers, products and operational data from scratch. This is not authorization to delete or reset any database.

## 1. Objective

Reduce the codebase to the smallest clear implementation of the product we intend to operate. Remove obsolete branches, compatibility paths, duplicate workflows and unused abstractions instead of carrying them forward for old data or old UI consumers.

The clean-start work must deliver:
- One authoritative model for each business workflow.
- One clear order-delivery task per delivery agent at a time.
- Atomic consolidated delivery for eligible seller orders belonging to one checkout.
- Server-enforced ownership, concurrency and lifecycle rules.
- A fresh database schema/data strategy that does not depend on legacy records.
- Fewer API shapes, frontend adapters, fallback branches, configuration reads and duplicate tests.

**Non-goals:** microservice extraction, speculative redesign, changing the business model, weakening authentication/authorization, removing financial/audit records that are legally or operationally required, or deleting data before the final schema and reset target are approved.

## 2. Source-backed findings and loopholes

### 2.1 Delivery-agent concurrency — confirmed gap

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
- The current available-job projection is seller-order oriented; a multi-seller checkout can therefore be represented as several rows even though the claim operation is one combined batch. The new API/UI should expose one batch card/task, with seller stops nested under it.

### 2.3 Other verified simplification opportunities

- `availableJobs()` queries ready orders and then fetches each checkout group inside stream filters. This creates repeated group reads and should become one repository-backed task query/projection.
- Delivery configuration is read through repeated raw SQL calls during claim. Load and validate a single typed configuration object once per transaction.
- The frontend delivery API uses `any`, maps order DTOs through the general order mapper and returns booleans for claim failures, losing server error details. Replace with typed task DTOs and explicit errors.
- Delivery profile lookup includes a legacy email fallback and tests specifically preserving it.
- `OrderRepository` exposes broad order reads; delivery eligibility should be expressed in narrowly scoped repository methods rather than loading all ready orders and filtering in Java.

These are targeted simplification opportunities, not a claim that every compatibility adapter or duplicate file in the repository has already been exhaustively identified. The implementation audit must find all consumers before deleting a path.

## 3. Target delivery business rules

### 3.1 One active task per agent

A delivery task is exactly one of:
1. **Single-order task:** one seller order.
2. **Consolidated task:** all eligible delivery-mode seller orders in one checkout group, claimed atomically and presented as one task.

An agent may own **at most one active task** at any time. A consolidated task may contain multiple seller orders/stops but still counts as one task.

- If an agent has an active single-order task, reject another single-order claim and reject a new consolidated-task claim.
- If an agent has an active consolidated task, reject every additional claim.
- An agent with no active task may accept one eligible single order or one eligible consolidated checkout.
- Do not allow mixing an already active single order with a new batch, or a batch with an additional standalone order.
- Once the task reaches the terminal delivered state (or an explicitly authorized cancellation/release), the agent may accept another task.
- Availability/online status is separate from task capacity. Going offline must not release or cancel an active assignment.

**Consolidated checkout eligibility:** at least two seller orders; same checkout group; delivery fulfilment only; all child orders ready for pickup; no child already assigned; within configured seller/route limits; one verified route snapshot; atomic assignment to one agent. Store Pickup orders are excluded and cannot be included in a rider batch.

### 3.2 Atomicity and concurrency

The active-task rule must be enforced by the backend, not only by hiding buttons:
- Lock the authenticated delivery-agent row before checking active assignments and before any claim.
- Check active task membership while holding that lock.
- For consolidated claim, lock all seller orders in deterministic order and validate every child before mutating any child.
- Assign all batch children in one transaction or assign none.
- Enforce uniqueness/consistency of one active task for the agent at the database/service boundary where practical; add a database constraint only if the model supports it without making terminal history impossible.
- Concurrent requests for two different orders by the same agent must result in exactly one successful claim.
- Two agents racing for the same order/batch must result in exactly one successful claim.
- Return a conflict response with a clear message when the agent is already busy.

### 3.3 Simplified delivery lifecycle

Use one task-level lifecycle:
`READY_FOR_PICKUP → ASSIGNED → PICKED_UP → DELIVERED`

- `READY_FOR_PICKUP`: seller has completed packing and made the seller order available.
- `ASSIGNED`: one agent owns the single task or entire consolidated batch.
- `PICKED_UP`: required seller stop(s) have been collected. For a consolidated batch, per-seller pickup confirmations are stop details; they do not create separate agent tasks.
- `DELIVERED`: buyer handover OTP succeeds for the task. A batch completes only when the task-level handover is valid and all required child orders are consistent.
- Cancellation/release is an explicit, authorized transition with inventory, payout and buyer/seller notifications handled exactly once.

Keep seller-specific order status and payment/refund facts where the marketplace requires them, but do not make the delivery agent manage separate lifecycle workflows for each child when the agent is completing one consolidated task.

### 3.4 Simplified delivery-agent experience

One screen with three sections:
1. **Available tasks:** single orders and one consolidated card per eligible checkout; show total stops, seller names, destination, distance and payout.
2. **My active task:** exactly one task; show ordered pickup stops, navigation, pickup confirmation, buyer handover and OTP.
3. **Completed:** delivered task history and earnings summary.

Remove:
- Separate accept controls for children inside one consolidated checkout.
- Duplicate batch and child-order action paths in the UI.
- Manual online/offline controls that imply an agent can accept work while already busy; keep availability as a simple “accepting jobs” switch only when no task is active.
- Boolean-only claim responses and silent failures; display server rejection reasons.

Do not add multi-task queues, background assignment, agent capacity scheduling or route optimization beyond the existing verified route limit unless explicitly approved.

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
| 1. Delivery invariant | Agent-row lock, active-task query, one-active-task guard on both single and batch claim, task-level availability projection. | Unit, integration and concurrency tests prove no second task can be claimed. |
| 2. Delivery UX/API | Typed task DTO, one consolidated card per checkout, one active-task view, simplified pickup/OTP completion. | Single and batch tasks work on mobile and desktop; no child-level duplicate claim actions. |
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
| Agent has active single order; tries another single order | Rejected with “complete your current delivery first”. |
| Agent has active single order; tries consolidated batch | Rejected; agent cannot hold two tasks. |
| Agent has active consolidated batch; tries any other order/batch | Rejected. |
| Agent claims two different single orders concurrently | Exactly one succeeds. |
| Two agents claim the same order/batch concurrently | Exactly one succeeds. |
| One child in a batch is not ready, assigned, cancelled or Store Pickup | Entire batch is unavailable/rejected; no partial assignment. |
| Route cannot be verified or exceeds configured limit | Batch is not offered/claimed; no silent fallback route. |
| Agent goes offline while task is active | Assignment remains; task can still be completed. No new task can be claimed. |
| Batch pickup stops completed in different order | Server tracks each required stop; batch remains one active task until handover completes. |
| Buyer OTP invalid or expired | Task remains active; no order is marked delivered. |
| Valid buyer handover OTP for batch | All child orders transition consistently to delivered exactly once; task capacity is released. |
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

1. **One active task rule:** this plan interprets your requirement as one task total per agent. A consolidated checkout counts as one task even if it contains multiple seller orders. An agent already carrying a single order cannot accept a new batch until the current task is completed. Confirm if this is intended.
2. **Batch membership:** should a consolidated task include only seller orders from the same checkout, or may it combine unrelated nearby buyer orders? Default recommendation: same checkout only for the first clean implementation.
3. **Pickup completion:** should each seller stop still require an individual pickup confirmation, while buyer delivery uses one shared OTP? Default recommendation: yes, because it preserves proof of collection without making the agent manage separate tasks.
4. **Return pickups:** should return pickup be part of the same one-active-task rule or remain a separately scheduled workflow? Default recommendation: include it in task capacity if a delivery agent is assigned.
5. **Database target:** which exact Oracle schema/environment is to be rebuilt? No destructive action until this is identified and explicitly approved.

## 10. Definition of done

- The new source has no compatibility behavior kept solely for old users, products or old API consumers.
- One delivery agent cannot own more than one active delivery task, including under concurrent requests.
- A multi-seller checkout is offered and accepted as one consolidated task, never as several independently claimable child rows.
- All critical delivery states and money/stock mutations are server-authoritative, atomic and tested.
- Fresh Oracle schema creation and application boot work from an empty schema.
- Buyer, Seller, Delivery, Daily Help and Admin critical journeys pass on the fresh schema.
- Dead code, unused config and obsolete docs are removed or updated with evidence.
- Actual database reset is performed only after target identity, backup and explicit approval are confirmed.
