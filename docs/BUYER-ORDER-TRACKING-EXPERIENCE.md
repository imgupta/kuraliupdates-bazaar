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
