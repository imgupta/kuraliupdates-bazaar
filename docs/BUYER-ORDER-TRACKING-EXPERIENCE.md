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
