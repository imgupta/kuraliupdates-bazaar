# Buyer order tracking experience

## Multi-order tracking carousel

The dedicated buyer tracking page keeps the selected order's status, ETA, timeline, rider details, map, payment and support actions as the primary view. When a buyer has more than one active checkout, a horizontally swipeable **Your other active orders** carousel appears immediately below the current order status/ETA card.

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
- Switching changes the selected order ID and reuses the existing single-order tracking page and its single 15-second polling loop. The live map continues to receive the same tracking snapshot as the page.
- Each order's existing buyer ownership checks remain authoritative on the backend. The carousel is a navigation aid, not an authorization boundary.
- No rider location is fetched for every card; detailed GPS remains scoped to the selected order.

### Acceptance and verification
- Existing single-order tracking remains unchanged when only one active order exists.
- Multiple active orders render horizontally with snap points and pagination dots.
- Card taps, swipe scrolling and dots switch the selected order.
- Checkout-group seller sub-orders are not duplicated.
- Delivered/cancelled orders are not shown as active.
- No API, persistence, payment, refund, location-sharing or deployment behavior changes.
