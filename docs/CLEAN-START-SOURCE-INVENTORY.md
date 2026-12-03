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
- Maximum active buyer orders, maximum pickup stops, maximum route distance, maximum added detour and maximum delivery-time gap.
- Whether independent checkout groups may be combined by default at launch.
- Whether additional orders may be added after the route has started.
- Per-seller pickup confirmation and OTP rule (recommended: pickup per seller stop; one OTP per checkout group; separate OTP for independent buyer orders).
- Whether return pickups consume route capacity.
- Exact isolated Oracle schema and environment for rehearsal. No reset or destructive SQL is authorized.

Proposed defaults (3 buyer orders, 4 pickup stops, 8 km route, 2 km detour) are proposals only and are not implemented or treated as approved settings.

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
- Added V70 route-capacity configuration columns with editable defaults: maximum 3 active buyer orders, 4 seller pickup stops, 2 km additional detour, multi-order batching enabled, independent-checkout batching enabled and additions after route start enabled.
- Exposed the new settings through the existing Admin delivery configuration API and Admin UI.
- Serialized rider claims by acquiring a database row lock on the authenticated delivery-agent record before order-row locks.
- Enforced active buyer-order and seller-pickup-stop limits in both individual and same-checkout claim paths. Same-checkout seller sub-orders count as one buyer order and multiple pickup stops.
- Enforced Admin switches for multi-order batching, combining independent checkouts and adding after route start.
- Added a Google Routes road-distance calculation for active seller pickups followed by distinct buyer drop-offs. Adding an independent checkout to an active route fails closed if verified route data is unavailable, exceeds MAX_ROUTE_KM or exceeds MAX_ROUTE_DETOUR_KM.
- Added a backend regression test for the active buyer-order capacity boundary.

Not yet implemented / verified:
- A persisted route/batch aggregate and route revision/stop ordering contract; the existing assigned-jobs API still returns seller-order rows. The new route calculation validates candidate compatibility but does not yet persist an explicit route plan.
- Delivery time-window / ETA compatibility enforcement. No reliable per-order promised delivery deadline is currently modeled in the inspected entity.
- Persisted route aggregate/revision/ordered stop list and delivery time-window compatibility. The portal now presents active buyer orders under one “My Active Route” section, but it does not yet render a backend-owned ordered stop list.
- Automated execution results for V70 against the target Oracle version and complete backend/frontend CI. CI has been triggered for the current head but was still running at the last status check.
- Full Workstream 0 inventory outside delivery, and identity/catalogue/order/migration deletion proof.

The initial defaults are now exposed as editable settings. Admin changes govern new claims/additions; existing accepted jobs are not automatically released. No database migration has been applied and no live route was changed.
