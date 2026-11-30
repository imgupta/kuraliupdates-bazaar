# Buyer and Daily Help — consolidated functional reference

> Consolidates buyer portal, tracking, seller-direct payment and Daily Help buyer experience. Original sections are retained to preserve requirements. Historical snapshots are not deployment proof; see `CURRENT-STATE.md` for latest merged status.



---

## Source: `BUYER-PORTAL-EXPERIENCE.md`

# Buyer Portal Experience — Maintained Functional Specification

**Documentation status (1 December 2026):** This is the maintained buyer UX/interaction reference, not an implementation branch status report. For merged-code and release evidence, use [Current State](CURRENT-STATE.md); API and persistence contracts are in [API](API.md) and [Database](DATABASE.md).

- Repository: `imgupta/kuraliupdates-bazaar`
- Branch: `feat/buyer-experience-complete-refresh`
- Base: `5d0bb5c66c0bec7ec3f33c76b2753144249a7d76` (PR #418 merge)
- Updated: 26 November 2026
- Scope: web buyer portal; no backend API, database, payment, hosting or runtime-topology changes in this refresh.
- Excluded: loyalty/referrals and iOS.

## UI map

| Screen | Component | Labels / fields / actions | State / responsive behavior |
|---|---|---|---|
| Buyer entry | `src/features/buyer/BuyerPortal.tsx` | Online Shop, Daily Help, cart, checkout, order tracking, negotiation chat | Existing authenticated context; overlays independently mounted |
| Search | `src/components/Buyer/BuyerHome.tsx` | Search products across Kurali shops; Search Daily Help services; Clear search; product, category, seller and catalogue price suggestions | Up to six suggestions for non-empty Online Shop query; existing English/Hindi/Punjabi search expansion; Escape closes; keyboard-focusable; no cart mutation |
| Discovery | `src/components/Buyer/OnlineShopHome.tsx` | Category tiles, Buy again, Featured local finds, deals, Recently viewed, sort, locality/stock/max-price filters, favourites and saved lists | Data-backed sections; recent/favourites/lists are browser-local |
| Product card | `src/components/Buyer/ProductCard.tsx` | Title, pack/unit, seller, locality/distance, stock, price/MRP/savings, Compare, Bargain, ADD or quantity decrement/increment | Mobile two-column grid; increment disabled at displayed stock; backend remains authoritative |
| Product details | `src/components/Buyer/ProductDetailsModal.tsx` | Price/MRP/savings, pack, seller details when supplied, Compare sellers, Bargain, Add to cart, Buy now, unit price when parseable | Bounded viewport, independent scroll, mobile safe-area padding; related category items labelled as not guaranteed equivalents |
| Seller comparison | `CompareSellersModal.tsx`, `comparableProducts.ts` | In-stock seller offers, locality/distance and ratings when present; Buy from..., Negotiate/Bargain | Exact normalized title and pack-size matching; one offer per seller; category similarity alone is not equivalence |
| Basket / checkout | `CartDrawer.tsx`, `CheckoutModal.tsx` | Existing quantity/removal, seller-grouped totals, checkout, seller-specific COD/UPI state | Existing server validation and seller-direct payments preserved |
| Tracking / support | `OrderTrackingPage.tsx`, `BuyerOrderIssuePanel.tsx` | Backend-backed order status and issue reporting | No fabricated delivery progress or hard-coded ETA |

## Unit-price derivation

`src/utils/productUnitPricing.ts` derives normalized price only from explicit numeric catalogue units: kg/g, L/ml or piece variants. It displays ₹/kg, ₹/L or ₹/piece. Ambiguous units such as `1 Pack`, zero quantities, invalid prices and unsupported units return no value. Display-only; checkout and persisted product prices are unchanged.

## API, data and transaction map

No API, DTO, controller, service, table, Flyway migration, transaction, payment instruction or order-state transition changes in this refresh. Search suggestions use the existing in-memory catalogue. Unit price and related-category items are client-side display derivations. Cart/checkout continue to use existing commerce APIs and server-side price, stock, seller, delivery and payment validation.

## Security, privacy and operations

- Suggestions use catalogue fields already visible to buyers; no new personal data is collected.
- Recently viewed, favourites and saved lists remain browser-local and are not cross-device synchronized.
- Category matches are not claims of interchangeable products. Seller comparison requires matching title and pack size.
- Client stock/price are informational; backend checkout remains authoritative.
- Rollback is a frontend revert; no schema/data rollback exists.
- Hosting region, live deployment, Oracle state and production readiness require separate verification.

## Verification commands

- `npm run lint`
- `node --import tsx --test --test-concurrency=1 tests/*.test.ts`
- `node --test --test-concurrency=1 tests/*.test.mjs`
- `npm run build:buyer`
- Unit price coverage: `tests/productUnitPricing.test.ts`; checkout isolation contract: `tests/buyerCheckoutIsolation.test.mjs`.
- Browser E2E, full backend Maven suite, exact-head CI and Render/Vercel runtime verification remain separate gates; do not infer them from local frontend checks.



---

## Source: `BUYER-ORDER-TRACKING-EXPERIENCE.md`

# Buyer Order Tracking Experience

## Purpose

Replace the buyer-facing order-tracking modal with a dedicated, responsive tracking workspace. The buyer portal renders the tracking page in place of the catalogue and cart while an order is selected; the Back to orders action returns to the buyer home.

## Buyer experience

- Full-page responsive layout with a wide desktop workspace and mobile-first stacked cards.
- Current order status and delivery estimate when the backend supplies one.
- Order lifecycle progress and recent status updates.
- Live delivery map using the shared tracking snapshot.
- Delivery partner identity and call action when available.
- Buyer delivery OTP only during the handover stage.
- Combined multi-seller pickup progress.
- UPI seller-payment panel, order issue reporting, delivered-order returns, item and price details, address and Buy again.
- Missing-order state with a safe return action.

## Live location data flow

1. Delivery partner browser collects GPS only while at least one order assigned to that partner is in an active delivery state.
2. The authenticated tracking API verifies the delivery session and independently verifies an active assigned delivery before persisting coordinates.
3. The buyer tracking page refreshes its tracking snapshot on a non-overlapping 15-second loop.
4. The same snapshot is passed to the map, avoiding a second buyer-side tracking poller.
5. The map displays rider/customer/seller context and the rider GPS freshness state.

Live coordinates are returned only while an order is actively assigned, picked up, or out for delivery. Historical delivered/cancelled orders do not expose the rider's last GPS coordinates. Delivery OTP remains restricted to the authenticated order owner.

## Map behavior and honest limitations

- Google Maps is used when the configured key is available.
- OpenStreetMap embed remains the no-key fallback; it refreshes the rider marker as the tracking snapshot changes.
- Straight-line distance is labelled as such and is not presented as road distance.
- An ETA is shown only when a backend ETA value exists. This change does not invent a route ETA from straight-line distance.
- A GPS freshness warning is shown when the last rider update is older than 30 seconds or no rider GPS has arrived.

## Validation

- Frontend regression test: `tests/buyerOrderTrackingPage.test.mjs`.
- Backend regression tests: `DeliveryTrackingServiceTest` covers idle GPS rejection, out-for-delivery rider access, and hiding GPS coordinates after delivery.
- Existing checkout, payment, OTP, issue, returns, and multi-seller order contracts are retained.

## Multi-order tracking carousel

The dedicated buyer tracking page keeps the selected order's status, ETA, timeline, rider details, map, payment and support actions as the primary view. When a buyer has more than one active checkout, a horizontally swipeable **Your active orders** carousel appears immediately below the current order status/ETA card.

### UI and interaction
- Mobile: horizontally scrollable cards with scroll snapping; the next card remains partially visible to signal swipe affordance.
- Desktop: the same horizontal row remains scrollable; cards are keyboard-focusable buttons.
- Each card shows order number, seller, current status, item count, total and ETA when available.
- Tapping a card switches the selected order in-place. Swiping to another card also switches the selected order and its live tracking data.
- Pagination dots below the row indicate the selected order; tapping a dot scrolls to that order.
- The carousel is hidden when there is zero or one active order.
- Active orders are restricted to the signed-in buyer by matching the buyer email or phone. Terminal orders are excluded.
- Seller sub-orders sharing one checkoutGroupId are represented by one carousel card, preserving combined-checkout tracking.

### Data, security and performance
- The existing buyer order collection is reused; no new API, database table, migration or vendor is introduced.
- Switching changes the selected order ID and reuses the existing single-order tracking page and its single 15-second polling loop. The previous order's tracking snapshot and pickup input are cleared immediately before selection changes, preventing stale rider/GPS details from appearing under another order. The live map continues to receive the same current-order snapshot as the page.
- Each order's existing buyer ownership checks remain authoritative on the backend. The carousel is a navigation aid, not an authorization boundary.
- No rider location is fetched for every card; detailed GPS remains scoped to the selected order.

### Acceptance and verification
- Existing single-order tracking remains unchanged when only one active order exists.
- Multiple active orders render horizontally with snap points and pagination dots.
- Card taps, swipe scrolling and dots switch the selected order.
- Checkout-group seller sub-orders are not duplicated.
- Delivered/cancelled orders are not shown as active.
- No API, persistence, payment, refund, location-sharing or deployment behavior changes.


## Tracking page layout update

- The order issue form is grouped under a dedicated **Help & Support** section instead of appearing beside the primary tracking content.
- The active-orders carousel is placed at the end of the tracking page so the selected order's status, progress, delivery information, details and support remain the primary content.
- Existing order switching, issue submission and tracking behavior are unchanged.



---

## Source: `BUYER-PORTAL-PAYMENT-LIFECYCLE.md`

# Buyer Portal — Seller-Direct Payment and Support Design

**Status (1 December 2026):** Maintained functional contract for seller-direct UPI/COD, buyer payment confirmation, expiry and refund boundaries. The original checkout/payment implementation is historical; use [Current State](CURRENT-STATE.md) for current merge and release evidence.  
**Migration history:** V48 (buyer ETA) and V49 (seller-direct payment, ownership, COD, support, idempotency) are part of the historical implementation sequence. Verify the deployed schema before relying on migration state.

## Fund-flow boundary

The buyer pays each seller directly using a seller UPI ID that an admin has explicitly verified and activated. KuraliUpdates does not receive, hold, pool, escrow, route or settle the funds. The platform records the buyer-submitted UTR and the seller's confirmation/rejection; it does not represent the UTR as bank-verified. Returning from an external UPI app is never a payment confirmation.

Admin verification is an explicit operational attestation after the admin checks seller ownership evidence outside this workflow. There is no bank-account ownership API or automatic UPI verification integration in this implementation.

## Payment lifecycle

```mermaid
stateDiagram-v2
  [*] --> AWAITING_PAYMENT: order created / verified destination snapshot
  AWAITING_PAYMENT --> AWAITING_SELLER_CONFIRMATION: buyer submits UTR
  AWAITING_SELLER_CONFIRMATION --> PAYMENT_CONFIRMED: seller confirms receipt
  AWAITING_SELLER_CONFIRMATION --> PAYMENT_REJECTED: seller rejects reference
  PAYMENT_REJECTED --> AWAITING_SELLER_CONFIRMATION: buyer submits a new UTR
  AWAITING_PAYMENT --> PAYMENT_EXPIRED: 24-hour expiry
  AWAITING_SELLER_CONFIRMATION --> PAYMENT_EXPIRED: 24-hour expiry
  AWAITING_PAYMENT --> CANCELLED: eligible order cancelled
  PAYMENT_REJECTED --> CANCELLED: eligible order cancelled
```

Each seller suborder has its own payment record and state. A multi-seller checkout therefore permits partial payment without marking the whole checkout paid. Seller dispatch-ready transition is blocked for UPI orders until that suborder's payment is seller-confirmed.

## Data model

- `SELLER_PAYMENT_DESTINATIONS`: one current UPI destination per seller; pending/verified/rejected status; active flag; verifier and timestamps.
- `ORDER_SELLER_PAYMENTS`: one immutable seller destination snapshot and expected payable per UPI seller suborder; buyer user ID; checkout group; UTR; seller decision; 24-hour expiry; refund status/reference.
- `SELLER_PAYMENT_AUDIT`: append-only actor/action/state/reason records for destination, payment, COD and issue-status actions.
- `ORDER_ISSUES`: buyer issue report scoped to an authenticated buyer user ID and seller suborder.
- `BUYER_CHECKOUT_IDEMPOTENCY`: buyer-user-scoped key and request hash with the created order/group reference.
- `ORDERS.BUYER_USER_ID`: stable order ownership independent of whether the account has an email address.
- `SELLERS.COD_ENABLED`: admin-controlled per-seller COD eligibility; existing sellers default to enabled.

The existing `ORDERS.PAYMENT_STATUS` remains the order-level summary: `PENDING_UPI`, `PAID`, `PAYMENT_EXPIRED` or `CANCELLED` as applicable. Seller payment detail is authoritative in `ORDER_SELLER_PAYMENTS`.

## API contract

| Actor | Method and path | Purpose |
|---|---|---|
| Seller | GET `/sellers/me/payment-destination` | Read own destination and verification state |
| Seller | PUT `/sellers/me/payment-destination` | Submit/change own UPI ID; change resets verification and activation |
| Admin | GET `/admin/payment-destinations?status=PENDING_VERIFICATION` | Review queue |
| Admin | POST `/admin/payment-destinations/{sellerId}/review` | Verify/activate or reject seller destination |
| Buyer | GET `/buyers/orders/{orderId}/payment` | Read own seller-suborder payment |
| Buyer | GET `/buyers/orders/checkout-groups/{groupId}/payments` | Read own per-seller payment obligations |
| Buyer | POST `/buyers/orders/{orderId}/payment/utr` | Submit UTR with idempotency key |
| Seller | GET `/sellers/me/payments` | Read only own seller payments |
| Seller | POST `/sellers/me/payments/{paymentId}/decision` | Confirm or reject buyer-submitted UTR |
| Buyer | POST `/buyers/orders/{orderId}/payment/refund` | Request seller-funded refund |
| Seller | POST `/sellers/me/payments/{paymentId}/refund` | Initiate, complete (with actual reference) or reject refund |
| Buyer | POST `/buyers/orders/{orderId}/issues` | Report order issue |
| Admin | GET/PATCH `/admin/payment-destinations/order-issues` | Triage and resolve buyer issues |
| Admin | GET `/admin/payment-destinations/cod-settings` | Read seller COD eligibility |
| Admin | PUT `/admin/payment-destinations/{sellerId}/cod` | Enable/disable COD for a seller |

All buyer payment/support operations use the authenticated buyer's stable user ID, not a caller-supplied buyer email. Seller payment operations derive the seller ID from the authenticated seller token. Admin review/configuration requires an active admin authority. Payment rows are locked for UTR, confirmation and refund transitions.

## Checkout integrity and delivery

- Checkout accepts only COD or seller-direct UPI. Card, netbanking and platform-wallet payment are not enabled.
- COD is rejected server-side when the seller's `COD_ENABLED` flag is off.
- UPI is rejected unless the seller destination is verified and active. Its UPI ID/payee name is copied into the seller payment row at order creation; later destination edits do not change existing instructions.
- Checkout uses a buyer-scoped `Idempotency-Key` and SHA-256 request hash. Reuse with a different payload conflicts; a matching key replays the created order/group.
- UTR submission has its own idempotency key and globally unique UTR reference.
- Multi-seller delivery fee is allocated proportionally to each seller suborder's subtotal (last suborder receives rounding remainder); seller payment amounts are updated after the final allocation.
- Existing admin-configured maximum seller count is enforced. Delivery checkout fails closed unless buyer coordinates and verified seller coordinates are present and valid; every seller must be within the configured radius. Combined route uses Google road distance when available; otherwise a nearest-neighbour verified-coordinate estimate with a road-detour factor is used. Multi-seller delivery is rejected when no combined route estimate can be established. The available route estimate also drives per-kilometre delivery fee.
- Combined route limit uses `MAX_ROUTE_KM`. Store pickup skips delivery-radius/route checks.
- UPI seller orders cannot enter `READY_FOR_PICKUP` until seller confirmation. Delivery claim APIs accept only ready orders.
- Buyer and seller cancellation closes unpaid payment obligations. Paid orders cannot be cancelled through the unpaid-cancellation path.
- A payment request expires after 24 hours. A scheduled one-minute sweep selects expired rows with Oracle `FOR UPDATE SKIP LOCKED`, atomically updates the seller payment and order summary, and appends an expiry audit event. Buyer/seller reads also invoke the same expiry sweep as a defensive fallback. No external bank callback or background settlement is used.

## Refund and issue handling

Refunds are seller-funded. A buyer may request a refund only after seller-confirmed payment. The seller can mark the refund as initiated, reject the request, or record completion only with an actual external refund reference. This is a seller attestation, not a bank-verified refund. The platform does not issue the transfer.

Buyer issues are linked to the authenticated buyer and exact seller suborder. Admin can mark an issue in review or resolved. Status changes are audited. The current issue UI supports missing item, wrong item, damaged, poor quality, not delivered, payment, refund and other.

## Operational and security notes

- Never accept UTR, screenshot, UPI app return, or client payment status as proof.
- Never derive UPI ID from phone number.
- Do not add an aggregator, platform wallet, escrow, pooled funds or seller payout automation without a new approved business/legal design.
- A seller editing its UPI destination immediately disables it and requires a fresh admin review.
- Buyer order/payment/issue access is scoped by stable user ID. Seller payment reads/decisions/refunds are scoped by the authenticated seller ID. Admin routes require ROLE_ADMIN.
- Audit rows include actor, role, action, previous/next state, reason and timestamp.
- Checkout keys are retained for replay protection. UTR references are unique across payment records.
- Do not log payment instructions, UTR values, buyer secrets or authentication tokens unnecessarily.


## Buyer UI map

| Buyer task | Component(s) | Primary actions and states |
|---|---|---|
| Discover/search catalogue | `BuyerHome`, `OnlineShopHome` | Shop/Daily Help switch; category/search; optional price/stock/sort filters; curated multilingual synonym matching |
| Product actions | `ProductCard`, `ProductDetailsModal` | ADD then quantity controls; favourite toggle; bargain; details; Buy Now isolated from saved basket |
| Favourites and lists | `BuyerSavedListsPanel` | Device-local favourites; create/delete named lists; add/remove products; add available items to cart |
| Checkout | `CheckoutModal`, buyer order API | Server revalidation; seller-grouped suborders; COD or verified seller-direct UPI; ETA only from admin configuration |
| Per-seller payment | `BuyerSellerPaymentPanel` | UPI instructions/payee snapshot; UTR submit; awaiting seller confirmation; confirmed/rejected/expired; seller-funded refund request |
| Support and status | `BuyerOrderIssuePanel`, `OrderTrackingPage` | Issue category/details; seller suborder status; delivery milestones; Buy Again at current catalogue price/stock |

## Bargain and checkout sequence

```mermaid
flowchart TD
  A[Buyer makes offer] --> B{Seller response}
  B -->|Reject or pending| C[Basket unchanged]
  B -->|Accept| D[Accepted offer snapshot]
  D --> E[Add agreed price to basket once]
  E --> F{Buyer checkout}
  F --> G[Server revalidates stock price offer and seller eligibility]
  G --> H[Create seller-owned suborders]
  H --> I{Payment method}
  I -->|COD enabled| J[Pending COD per seller]
  I -->|Verified seller UPI| K[Separate UPI obligation per seller]
  K --> L[Buyer submits UTR]
  L --> M[Seller confirms or rejects]
  M --> N[Only confirmed seller suborder becomes paid]
```

## Migrations and rollback

- V48: re-versions the ETA column migration. This removes the duplicate V22 version collision with the existing bargain lifecycle migration.
- V49: adds order buyer-user ownership and seller COD configuration; creates seller destination, seller payment, payment audit, order issue and checkout idempotency tables/indexes.
- No staging database was modified during implementation.
- Before applying V48/V49 in any environment, take a database backup and verify Flyway migration discovery on the exact deployment artifact.
- Do not drop V49 tables in a live environment after payment/issue records exist. A rollback should first disable seller UPI destinations and return new checkouts to COD where enabled, preserve all existing payment/audit/issue records for reconciliation, then use a reviewed data-preserving schema rollback plan.

## Explicit verification gaps

- No UPI bank API/PSP verification; admin attestation and seller confirmation are operational controls, not bank verification.
- No external refund execution or independent refund verification; seller records the actual refund reference.
- No UPI bank API/PSP ownership or independent refund verification is integrated; admin attestation and seller-entered refund reference remain operational controls.
- Delivery checkout is rejected when verified seller or buyer coordinates are missing/invalid; store pickup remains available where enabled.
- Search synonym coverage is a curated English/Roman Hindi/Devanagari/Gurmukhi grocery MVP, not a general Indic transliteration engine. Favourites and saved lists persist in the current browser/device and are not synchronized across devices.
- Full accessibility review and staging mobile/desktop usability acceptance remain to be recorded.
- CI, Oracle migration execution, staging buyer/seller/admin E2E, concurrency/idempotency rehearsal and production deployment have not been claimed until GitHub/staging evidence is available.


## Seller-direct UPI Intent launch (initial integration)

The first UPI Intent phase adds a standard `upi://pay` deep link for each seller-owned payment snapshot. The link is generated server-side from the immutable seller VPA/payee snapshot, exact seller payable, payment ID and order ID. It is returned as `upiIntentUri` only when the server-side feature flag is enabled.

Configuration:

- `kurali.payments.upi-intent.enabled` is controlled by `KU_UPI_INTENT_ENABLED` and defaults to `false`.
- `kurali.payments.upi-intent.scheme` is controlled by `KU_UPI_INTENT_SCHEME` and defaults to `upi`.
- The buyer UI opens the link only when it begins with `upi://pay?`.
- Each seller suborder receives its own intent link and payment amount. A multi-seller checkout therefore requires one payment per seller.

This is an app-switch/intent launch only. It is **not** an NPCI UPI Plug-in SDK, bank acquiring integration, payment gateway, server-side payment verification, or automatic settlement confirmation. The app return URL, UPI app result, screenshot and UTR are not trusted as proof. Existing seller confirmation remains authoritative until an acquiring bank provides a documented server-to-server status API and webhook contract.

No bank credentials are required to create a standard seller-VPA intent link. When SBI or another acquiring bank is selected, its merchant ID, API key, signing secret and webhook secret must be configured only as backend runtime secrets (prefer Render environment variables or secret files). GitHub Actions Secrets should be used only for CI jobs that genuinely need those values; never put bank secrets in Vite variables, mobile app bundles, source control, logs or API responses. Live bank verification remains disabled until the bank's sandbox, signature scheme, status API, refund contract and production approval are available.

Operational enablement is deliberately opt-in: set `KU_UPI_INTENT_ENABLED=true` on the backend only after confirming that the seller destinations are verified and active, and after validating the UPI app-switch experience on supported Android/iOS devices. This flag does not enable automated payment confirmation.

## G1 financial contract checkpoint

The financial vocabulary and open tax/fee decisions are defined in [Order Financial Contract](ORDER-FINANCIAL-CONTRACT.md). This is contract-only: seller-direct payment, UPI confirmation, COD, seller-funded refund and checkout behavior are unchanged. G1 adds no fee/tax calculation or collection.



---

## Source: `DAILY-HELP-BUYER-EXPERIENCE.md`

# Daily Help buyer experience

## Product direction

Daily Help is a local, task-first household-help booking experience. The buyer should understand the available task, hourly price, duration, date, local professional window and estimated total before confirming a booking.

This release improves the buyer presentation and interaction without changing provider operations, API payloads, database schema, marketplace settlement, professional verification, booking eligibility, or OTP lifecycle.

## Buyer journey

1. **Discover:** A warm, mobile-first landing area explains the service, shows the buyer locality when available, and offers catalogue-backed search and category filters.
2. **Choose a task:** Service cards show the configured service image (when present), category, name, description and hourly price. No fabricated rating, savings, response-time, trust, or verification claims are shown.
3. **Configure:** The buyer selects a supported duration and India-local date. The duration choices remain hourly and respect the service's configured minimum hours.
4. **Find availability:** The buyer sees windows returned by the availability API. Selecting a window reveals valid 15-minute start-time choices that fit the requested duration and current India-local time.
5. **Review:** The buyer sees the selected professional, date, start/finish time and estimated total before confirming.
6. **Confirm:** The existing buyer API submits the service, buyer profile snapshot, address, locality, scheduled start, requested hours and slot ID. The backend remains authoritative and revalidates eligibility and conflicts. A visible window is not a reservation/hold.
7. **Track:** The buyer sees the existing booking state, assigned professional when available, start OTP only at ARRIVING/READY_TO_START, and the elapsed service timer only after IN_PROGRESS. Completion OTP remains gated by the existing backend response.

## UX and accessibility

- Responsive layout, mobile bottom-sheet booking flow and desktop dialog presentation.
- Search input has an accessible label; category controls expose pressed state.
- Booking dialog exposes dialog semantics, modal state and a labelled heading.
- Date, duration and time controls are keyboard-operable buttons/native inputs.
- Loading, empty availability, API failure, and booking-conflict states are explicit.
- Availability errors have a retry action. Booking conflicts refresh availability and clear the stale selected window.
- No unverified "Trusted" badge or fabricated professional rating is displayed.

## Deliberately out of scope

- Recurring/subscription household help.
- Multi-task bundles or multiple service lines in one booking.
- Professional favourites, chat, worker preference filters, background checks or badges not supported by verified data.
- Cancellation/refund policy changes.
- Backend, Oracle/Flyway, authentication, authorization, pricing, booking conflict, payment, or OTP changes.
- Any claim that selecting a slot reserves it.

These capabilities require separate product, backend, operational and legal design. The current booking contract supports one service per booking and an availability discovery request followed by server-side booking revalidation.

## Acceptance checklist

- [ ] Search matches service name, category and description.
- [ ] Category chips filter the active catalogue.
- [ ] Service cards display configured hourly price and description only.
- [ ] Date and duration changes trigger a fresh availability lookup.
- [ ] Start times are 15-minute increments, fit the slot and duration, and exclude past times for today.
- [ ] A buyer cannot confirm without a selected valid slot/time.
- [ ] Booking payload remains compatible with the existing buyer API.
- [ ] Booking failure refreshes availability and clears stale selection.
- [ ] OTP visibility and service timer remain tied to the existing booking statuses.
- [ ] Frontend typecheck, build, Daily Help regression tests, backend tests and browser E2E complete on the PR head.
- [ ] Manual mobile and desktop staging acceptance is recorded separately; CI alone does not prove visual quality or live booking success.

## Operational notes

The backend's Asia/Kolkata date/time semantics remain unchanged. A visible slot is discovery data only; competing buyers can see the same window and the booking transaction decides the winner. HTTP 409/conflict responses must be treated as a request to choose another available time. Never bypass professional verification or booking conflict checks to make availability appear.
