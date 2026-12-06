# Clean-start source inventory — delivery and compatibility baseline

**Status:** Initial source-verified inventory for PR1. This is not a complete Workstream 0 sign-off and does not authorize behavior changes or data deletion.
**Inspected baseline:** `main` at `e3692d39fac4202a48bccb88861a188738816fc7` (3 December 2026).
**Scope inspected:** Delivery service, controller, order and agent repositories/entities, delivery domain API, current multi-order audit, delivery workflow and database reference.

## 1. Current delivery implementation (source-verified)

| Concern | Current source | Observed behavior | Required disposition |
|---|---|---|---|
| Available work | `DeliveryService.availableJobs` | Loads all `READY_FOR_PICKUP` orders, filters Store Pickup and assigned orders in Java, collects checkout IDs, then re-reads checkout groups to determine readiness. | Replace with repository-backed projection that returns one checkout task with seller pickup stops nested; verify query plan and preserve single-seller checkouts. |
| Individual claim | `DeliveryService.claim` | Locks only the requested order, verifies it is ready and not Store Pickup, then assigns the agent. It does not serialize against a different order claimed by the same agent. | Agent-row lock and one active route/batch invariant must serialize all claim/add operations. |
| Checkout claim | `DeliveryService.claimCheckoutGroup` | Locks checkout children; checks combined-delivery enablement, seller count, Store Pickup, child readiness and route distance; assigns every child to one agent. | Integrate checkout group as one buyer order in a route; do not conflate seller child count with buyer-order capacity. |
| Independent-order batching | Current claim APIs | No route-level record for combining independent checkout groups. Individual and same-checkout claims are separate endpoints. | Add multiple independent buyer orders only through one route/batch aggregate and server-side compatibility evaluation. |
| Agent concurrency | `DeliveryAgentRepository`, `OrderRepository` | Agent repository has no pessimistic-lock lookup. Order repository has order and checkout-group locks only. | Add agent-row lock before claim/add/release; define deterministic lock order and route revision. |
| Route validation | `GoogleRoutesService`, `DeliveryService.claimCheckoutGroup` | Checkout route uses persisted positive distance when present; otherwise recalculates through Google Routes. Unavailable route fails closed. | Fresh checkout should guarantee route snapshot; remove fallback only after consumer and data-contract proof. New add-to-route must use verified road-route data only. |
| Delivery profile identity | `DeliveryService.findAgentForUser` | Resolves by immutable user ID first, then falls back to case-insensitive email for a profile with empty `USER_ID`. | Remove email fallback only after identity/profile creation paths, migrations, tests and all consumers are proven canonical. |
| Pickup lifecycle | `confirmSellerPickup` | Confirms each seller order independently and changes it to `PICKED_UP`. | Preserve seller-stop confirmation in the new route model unless owner approves a different policy. |
| Handover OTP | `claimCheckoutGroup`, `verifyDeliveryOtp`, `resendDeliveryOtp` | Combined checkout children share one OTP. Combined completion currently requires every child picked up and completes the whole checkout group. An individually claimed seller order can complete independently. | Preserve PR2 rule: one checkout group shares one buyer handover OTP; independent buyer orders each retain their own OTP. Never expose OTP in seller DTOs/history/logs. |
| Payout | `claim`, `claimCheckoutGroup`, `verifyDeliveryOtp` | Payout is snapshotted at claim; combined checkout payout is stored once on first child and zero on siblings. A legacy completion fallback calculates payout when snapshots are absent. | Preserve immutable payout snapshots; remove fallback only after fresh-order guarantees and zero-live-reference proof. |
| API errors | `src/services/domains/deliveryApi.ts` | Current agent and available-job reads catch failures and return null/empty arrays; claim mutations return booleans and swallow server conflict details. Some calls use `any`. | Typed DTOs and explicit domain errors; expose actionable server reasons. Do not silently turn authorization/network errors into empty work lists. |
| Client order mapping | `deliveryApi.ts`, `src/entities/orderMapping.ts` | Delivery reads map backend order responses through the general order mapper. | Replace with a delivery-task projection only when backend contract and every portal consumer migrate together. |

## 2. Existing endpoints and ownership

| Method | Path | Current purpose |
|---|---|---|
| GET | `/delivery/me` | Current authenticated delivery profile |
| PUT | `/delivery/me/availability` | Accepting-jobs availability switch |
| GET | `/delivery/jobs/available` | Available seller-order rows |
| GET | `/delivery/jobs/mine` | Active assigned seller-order rows |
| GET | `/delivery/route` | Persisted active rider route with ordered seller pickup and buyer drop-off stops |
| POST | `/delivery/jobs/{orderId}/claim?agentId=...` | Claim one seller order |
| POST | `/delivery/jobs/checkout/{checkoutGroupId}/claim?agentId=...` | Claim all seller orders in one combined checkout |
| POST | `/delivery/jobs/{orderId}/confirm-pickup` | Confirm one seller pickup |
| POST | `/delivery/jobs/{orderId}/resend-otp` | Resend buyer handover OTP under database-backed resend guard |
| POST | `/delivery/jobs/{orderId}/verify-otp` | Verify handover OTP and complete eligible delivery |

The authenticated principal is checked for the delivery role by the controller; the service resolves the profile from the authenticated user's `USER_ID` first. The `agentId` request parameter is checked against the resolved profile, not trusted as ownership proof.

## 3. Confirmed correctness gaps to address in PR1

1. **Same-agent concurrent claims:** two requests for different orders can lock different order rows and race to assign both to one agent. There is no agent-level serialization or active-route database invariant.
2. **No independent buyer-order route batching:** current combined delivery is limited to seller children of one checkout group.
3. **Repeated group reads:** available-job projection loads broad ready-order rows and repeatedly fetches checkout groups.
4. **Legacy identity fallback:** email matching remains reachable when a delivery profile has no `USER_ID`.
5. **Legacy route fallback:** combined claim recalculates route when the stored snapshot is absent.
6. **Critical API failure suppression:** delivery API reads can present failures as empty data; claim operations return booleans, hiding the backend's reason.
7. **Lifecycle projection mismatch:** available and assigned APIs expose order rows rather than one agent-owned route with nested buyer orders and seller stops.

These are source observations, not proof that all associated tests or migration dependencies have been enumerated.

## 4. Safety invariants that must remain

- Store Pickup never enters a delivery route.
- Checkout group seller sub-orders remain distinct seller orders and financial records.
- One checkout group is one buyer delivery and shares its handover OTP across seller children.
- Independent buyer orders combined into a route retain separate OTPs, customer/order/payment/ledger records and delivery completion.
- Delivery OTP is withheld until pickup and must not appear in seller DTOs, order history or logs.
- Payout snapshots are immutable after claim; no current rate recalculation for already-claimed work.
- Going offline must not release accepted orders.
- Completing one independent buyer order must not complete other route orders.
- Server-side authentication, ownership, authorization, idempotency, audit and concurrency controls remain mandatory.

## 5. Deletion and compatibility proof register

| Candidate | Current references found | Safe to delete now? | Proof still required |
|---|---|---|---|
| Email-based delivery profile fallback | `DeliveryService.findAgentForUser`; `DeliveryAgentRepository.findByEmailIgnoreCase`; tests must be searched on PR1 branch | No | All profile creation, admin linking, registration, migration, fixtures and test consumers; enforce non-null unique `USER_ID` on a verified schema path. |
| Route-distance recalculation fallback | `DeliveryService.claimCheckoutGroup` -> `GoogleRoutesService.calculateCombinedRouteKm` | No | Prove every new checkout persists a verified route snapshot; classify existing/legacy records; remove only after no valid current flow depends on fallback. |
| General order mapper in delivery API | `deliveryApi.ts` imports `mapBackendOrder` | No | Enumerate all Delivery portal consumers and move them atomically to typed route/task DTOs. |
| Boolean claim API result | `claimDeliveryJob`, `claimDeliveryCheckoutGroup` | No | Migrate every caller to typed success/error contract and verify conflict UI paths. |
| Broad ready-order query | `OrderRepository.findByStatus` used by delivery availability | No | Replace with projection query; check other repository consumers before altering/removing method. |
| Shared checkout OTP behavior | Current backend and PR2 correctness contract | **No — preserve** | Must not be removed; separate OTP applies only to independent buyer orders in a route. |
| Individual claim endpoint | `POST /delivery/jobs/{orderId}/claim` | No | Keep a single canonical route-add operation only after all callers and API contract are migrated. |

## 6. Workstream 0 still outstanding

The following inventories are not yet complete and must be finished before claiming Workstream 0:
- All identity and role-profile fallback paths, migrations and account-linking consumers.
- Product/catalogue DTOs, adapters, legacy status/category shapes and frontend re-exports.
- All order/checkout DTOs, grouping adapters, route snapshots and financial fallback branches.
- Full delivery lifecycle, cancellation/reassignment/release/return pickup and payout adjustment paths.
- All migration/entity/JDBC/native SQL/table/constraint/sequence/seed dependencies, reconciled against the current intended schema.
- Frontend `any` usage, duplicate API clients, catch-and-return patterns, unused hooks/components and feature-flag/config aliases.
- Seller billing-plan source-of-truth document and open billing work. The requested `docs/SELLER-REVENUE-BILLING-IMPLEMENTATION-PLAN.md` was not found on the inspected main SHA; billing scope is blocked until located.

## 7. Owner decisions required before implementing policy-dependent behavior

The clean-start plan has no numbered §9 decision list: its §9 is a review/merge gate. The following policy values remain unresolved in the plan and must be confirmed before coding the affected behavior:
Implemented route defaults on the PR1 branch: 3 active buyer orders, 4 seller pickup stops, existing 8 km maximum route distance, 2 km additional detour; independent-checkout batching and additions after route start are enabled by Admin switches. These defaults are editable and have not been applied to a live database.
- Maximum buyer ETA gap is intentionally unset. Admin must choose a value from 1–240 minutes before independent checkout batching is permitted.
- Whether return pickups consume route capacity remains unresolved; return pickups are not part of the grocery delivery route implementation.
- Exact isolated Oracle schema and environment for rehearsal remain unresolved. No reset or destructive SQL is authorized.

## 8. Evidence and limitations

Inspected at exact baseline `e3692d39fac4202a48bccb88861a188738816fc7`:
- `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/DeliveryService.java`
- `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller/DeliveryController.java`
- `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/repository/OrderRepository.java`
- `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/repository/DeliveryAgentRepository.java`
- `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/entity/DeliveryAgentEntity.java`
- `src/services/domains/deliveryApi.ts`
- `src/entities/orderMapping.ts`
- `docs/PR2-MULTI-ORDER-CORRECTNESS.md`
- `docs/MULTI-ORDER-GAP-AUDIT.md`
- `backend-java-spring/MULTI_SELLER_DELIVERY.md`
- `docs/SELLER-OPERATIONS.md`
- `docs/FINANCIAL-AND-ORDER-COMMERCE.md`
- `docs/DATABASE.md`

No Oracle dictionary export was available in the initial source review. No database was connected or changed. The subsequent PR1 implementation adds a forward-only Flyway migration (V70) and application code; the migration has not been applied to an environment. No data reset, payment/refund semantics, OTP behavior, authentication, secrets, hosting or deployments were changed. This document is an initial delivery-focused inventory, not the completed codebase-wide deletion manifest.

## 9. PR1 implementation progress (source changes; runtime unverified)

Implemented on the PR1 branch after the inspected baseline:
- V70 adds editable route-capacity and batching switches: maximum 3 active buyer orders, 4 seller pickup stops, 2 km additional detour, batching enabled, independent checkout combination enabled and adding after route start enabled. The existing 8 km maximum route setting is reused.
- V71 creates DELIVERY_ROUTES, DELIVERY_ROUTE_ORDERS and DELIVERY_ROUTE_STOPS. One OPEN/IN_PROGRESS route per rider is enforced by an Oracle function-based unique index. Route revisions preserve stop IDs and completion timestamps.
- Admin delivery configuration API/UI exposes route limits and switches. The buyer ETA gap remains nullable and independent-checkout additions fail closed until Admin explicitly sets it.
- Rider claims, seller pickup confirmation and buyer delivery completion acquire the rider row lock before order locks, serializing route mutations.
- Individual claims and same-checkout claims attach orders to the rider's persisted route. Seller child orders remain separate pickup stops; checkout children count as one buyer delivery.
- Independent checkout additions validate active buyer-order count, seller pickup stops, ETA gap, verified road route, total route distance and additional detour. After route start, Google Routes calculation originates from the rider's latest GPS coordinates and excludes already-collected seller stops. Missing ETA, GPS or road-route data fails closed.
- GET /delivery/route returns the persisted route and ordered stops. Delivery portal displays the backend-owned stop sequence. Route order is deterministic (remaining seller pickups, then distinct buyer drop-offs), not a continuously optimized navigation itinerary.
- Each independent buyer order retains its own OTP and delivery completion; checkout seller children preserve their existing shared checkout OTP. Financial/order/payment records and immutable payout snapshots are unchanged.
- Regression tests cover route capacity, ETA compatibility, road-route acceptance and fail-closed route availability.

Remaining / not verified:
- Return pickup capacity and route handling are not implemented.
- ETA compatibility uses PLACED_AT + ESTIMATED_DELIVERY_MINS (or Admin's configured estimate); it is not a customer-promised SLA.
- Full Workstream 0 inventory outside delivery, identity/catalogue/order/migration/dead-code deletion proof, and seller billing plan reconciliation remain incomplete.
- V70/V71 have not been applied to Oracle. No target Oracle migration rehearsal, live route/API staging test or deployment has been performed.
- CI on the current branch head is being rerun after regression-test fixes; do not claim it passed until exact-head results are complete.

No database was connected or changed, no data reset was run, and no deployment was performed.


## 7. Implementation reconciliation against main (6 December 2026)

The original inventory above is a historical baseline, not a statement that every listed gap remains open. Reconcile it against the following merged/current implementation before proposing another change.

| Original finding | Current source disposition | Remaining action |
|---|---|---|
| Rider claim operations did not serialize on the agent | Addressed by merged PR #490: rider-row lock is acquired before candidate order locks for claim, seller pickup and delivery completion | Preserve this lock order in every new rider mutation; PR #498 adds the same guard before delivery OTP resend |
| Independent buyer orders could not share one route | Addressed by merged PR #490: persisted route headers/order links/stops, capacity, road-route, detour and ETA-gap checks support independent checkout additions | Complete route lifecycle/partial-completion tests; do not merge separate customer orders or their OTP/payment/payout state |
| Available-job reads repeated checkout-group queries | Being addressed in PR #498 by a repository-backed dispatchable-ready projection | H2 repository execution and exact-head CI must pass; preserve all-children-ready semantics |
| Delivery API used weak generic order mapping and swallowed some failures | Partially addressed by merged PR #491 typed route contract; `deliveryApi.ts` still maps available/assigned job DTOs through `mapBackendOrder` and returns boolean claim results | Trace every DeliveryPortal and backend-sync consumer before replacing the mapper; preserve actionable HTTP errors and auth expiry |
| Rider completion used browser-estimated payout | Being corrected in PR #498: completion now returns the server verification result without locally estimating payout or mutating rider earnings | Verify the portal refreshes backend order, rider and route state after success |
| Return pickup was not integrated with forward routes | Return pickup is already implemented as a distinct `SellerReturnService` lifecycle: available, claim, assigned, pickup and seller handover | Keep it separate from forward delivery batches; strengthen its own agent lock, ownership and replay tests if needed |
| Cancellation/reassignment route cleanup | Buyer/Admin cancellation intentionally rejects assigned orders; no forward-order reassignment writer was found in the inspected Java source | Do not add reassignment without explicit authorization, state transition, audit, payout and route-membership rules |
| Legacy delivery identity fallback | Still exists for profiles with null/blank `USER_ID`; conflicting links are rejected by PR #497 | Keep fallback until approved read-only linkage counts and account-linking workflow prove safe removal |
| Legacy checkout route-distance fallback | Still exists when an older checkout has no positive persisted route snapshot | Keep for compatibility until all checkout creation paths and legacy order population are proven to persist verified route snapshots |
| Payout fallback for historical orders | Still exists for claimed orders without immutable payout snapshots | Do not remove until legacy-order population is proven absent; never recalculate already-snapshotted payouts |

### Current source boundaries

- `DELIVERY_ROUTES`, `DELIVERY_ROUTE_ORDERS` and `DELIVERY_ROUTE_STOPS` are dispatch projections; `ORDERS` remains authoritative for each buyer/seller commercial order and its state.
- A checkout with multiple seller suborders remains one buyer delivery unit for route capacity, with separate seller pickup stops and the existing checkout-level handover OTP contract.
- Independent checkout orders on one rider route keep separate OTPs and complete independently.
- Return cases use `SELLER_RETURN_CASES` and `SELLER_RETURN_EVENTS`; they do not enter forward-delivery route capacity.
- The schema ownership CI script is lexical only. It scans checked-in application profile configuration for Flyway-disable and Hibernate-create/update overrides, but does not prove live Oracle dictionary state, dynamically assembled SQL, external writers, environment-variable overrides or provider-side data.


## 8. PR #498 completion-branch reconciliation (6 December 2026)

The following source changes are now present on the PR #498 feature branch. They are not yet merged to `main`; this inventory records branch-level evidence only.

| Area | PR #498 source change | Verification boundary |
|---|---|---|
| Delivery OTP resend concurrency | Locks the authenticated rider row before the order row, preserving the rider-first lock order used by forward-delivery mutations | Mockito regression test verifies rider-row lock precedes order-row lock |
| Available-job dispatch | Replaces repeated checkout-group reads with one JPQL repository projection; multi-seller checkout children are withheld unless every child is ready, unassigned and delivery-mode | H2 fixtures cover standalone and one-child jobs, partial/full multi-seller readiness, assigned siblings, store pickup and non-ready orders |
| Browser completion authority | Removes client-estimated payout and optimistic order/rider financial mutations after OTP verification | Static regression guard checks backend verification and portal refresh path |
| Independent delivery completion | Keeps independent buyer orders separate while preserving atomic completion for a true combined seller checkout | Existing service tests cover separate seller jobs and combined checkout; new source guard records the route-stop key and completion semantics |
| Route closure and stop identity | Route completion is performed only when no active forward-delivery orders remain; stop updates are keyed by route, stop type and order identity | H2 fixture tests plus static regression guards; not a database-backed route lifecycle integration test |
| Seller returns | Claim, pickup and seller handover now lock the rider row before the return-case row | New static regression guard verifies lock order and that return service does not join forward route tables |

### ### Delivery API compatibility: current branch state

`src/services/domains/deliveryApi.ts` now maps typed `AvailableDeliveryJobResponse` and `DeliveryJobResponse` payloads through a delivery-owned `toDeliveryOrderViewModel`; it no longer imports or calls `mapBackendOrder`. Claim endpoints now return `Promise<void>` and throw on HTTP conflict/error instead of returning a boolean. The portal still projects these values into the shared `Order` UI type, so a full route/task view-model migration across child components remains future compatibility work. Primary job/route reads throw actionable errors; current-agent lookup still treats a non-success response as no current profile.

### Evidence still required before clean-start/schema work can be called complete

- The schema scanner reports migration objects and lexical runtime references; it does not yet reconcile every column, nullability rule, foreign key, index expression, sequence, trigger, view, stored procedure or seed against all JPA/JDBC/native SQL consumers.
- The migration source inventory does not prove which versions have been applied to any Oracle environment.
- Identity/profile fallback cannot be removed until read-only linkage counts and the supported account-linking workflow are reviewed.
- Catalogue/product/order compatibility adapters cannot be deleted based on name-level searches alone; every caller and response contract must be traced.
- No isolated Oracle schema bootstrap/rehearsal has been run. Any future rehearsal must use a separately provisioned disposable schema/database, with an explicit allowlist and no shared staging credentials.
- Seller commercial billing and historical financial snapshot behavior remain read-only review items; no financial behavior is changed by these PRs.

No Oracle connection, dictionary query, migration, reset, live-data write or deployment was performed as part of this reconciliation.


## 9. Seller commercial billing and financial snapshot source-of-truth (source audit)

The source call graph confirms separate but connected billing layers. These are not interchangeable and must remain distinct during clean-start work.

| Concern | Source of truth | Writer/consumer behavior | Compatibility boundary |
|---|---|---|---|
| Seller plan terms | `SELLER_COMMERCIAL_TERMS`, effective-dated by seller and effective date; V56 assigns stable `TERM_ID` | Admin `PUT /admin/sellers/{sellerId}/commercial-terms` upserts the effective term; approved plans are COMMISSION, SUBSCRIPTION or HYBRID | Preserve term history and term IDs; do not collapse to one mutable seller-level plan field |
| Order-time commission terms | `ORDER_FINANCIAL_SNAPSHOTS` | `OrderFinancialSnapshotService` reads the effective seller term at order creation and snapshots pricing model, rate, term ID and commission basis | `SellerCommercialLedgerService` uses the immutable order snapshot first; effective-dated terms are fallback only for legacy orders without a snapshot |
| Seller platform fee | `SELLER_PLATFORM_FEE_RULES` at order creation, copied into `ORDER_FINANCIAL_SNAPSHOTS`; accrued charge in `SELLER_ORDER_CHARGES` | Snapshot includes fee model/value/active flag/rule ID/basis. Ledger accrual uses snapshot first and V64 rule lookup only for pre-snapshot legacy orders | Do not recalculate historical charges from current fee configuration |
| Monthly subscription invoice | `SELLER_SUBSCRIPTION_INVOICES` plus `SELLER_COMMISSION_LEDGER` | `SellerSubscriptionBillingService` selects each approved seller's latest effective SUBSCRIPTION/HYBRID term with positive monthly fee, issues one invoice per seller/period, and records a SUBSCRIPTION ledger entry. External payment is recorded separately | This is a platform subscription invoice, not a customer order charge or a consolidated seller statement |
| Consolidated seller billing statement | `SELLER_BILLING_INVOICES`, `SELLER_BILLING_INVOICE_LINES`, `SELLER_BILLING_ALLOCATIONS` | `SellerBillingInvoiceService` builds lines from unbilled commission, commission reversal and seller platform-fee charge sources; unique source identity prevents rebilling. Prepaid credits allocate to oldest due invoices | V69 marks the document as COMMERCIAL_STATEMENT with tax NOT_ASSESSED; source explicitly says it is not a statutory tax invoice. Notice outbox remains pending because no delivery worker/provider is configured |

### Verified financial invariants

- A financial snapshot is created from effective-dated terms/rules and records its snapshot hash/version; later configuration changes must not rewrite historical order terms.
- Commission accrual is gated on a paid order and uses the snapshot's pricing model, rate and commission basis when available. Legacy effective-term lookup is retained only when the order predates snapshots.
- Seller platform fee accrual uses the snapshot active flag/model/value/basis when present; legacy V64 rule lookup remains for orders without snapshots.
- Commission reversal is a separate negative ledger entry after confirmed refund; it does not mutate the original commission row.
- Consolidated seller billing statements draw from immutable ledger/charge source rows and exclude source IDs already invoiced.
- The invoice preview is read-only. Issuance is idempotent per seller/period, and prepaid allocations are serialized by seller row lock and applied oldest-due-first.
- Billing tax is explicitly NOT_ASSESSED in the current commercial statement flow. This source audit does not activate GST invoicing or email delivery.

The source review is complete for the plan-to-snapshot-to-ledger-to-invoice relationship. It does not prove deployed Oracle data, applied migration state, actual seller terms, historical snapshot coverage counts or production billing correctness; those remain read-only environment verification gates and no database was queried.
