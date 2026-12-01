# Buyer and Daily Help — current functionality

## Buyer account and discovery

Buyer can register/sign in using the configured OTP channel policy, manage profile and saved delivery addresses, browse/search local products, compare sellers and add items to cart. Product/category/seller data shown in the UI is informational until checkout; backend is authoritative for seller ownership, price, discount, stock and delivery eligibility.

## Cart and checkout

- Buyer confirms a delivery address and payment method.
- Server validates product IDs, seller ownership, current catalogue price, stock, accepted bargain offer and delivery rules.
- Multi-seller checkout creates seller-owned suborders linked to one checkout group.
- Buyer sees order totals and configured charges. Product GST and platform/delivery charges must remain distinct according to approved configuration.
- Grocery buyer payment is direct to the seller. KU does not collect, pool, escrow or automatically split product funds.

## Bargaining

Buyer may initiate a negotiation where enabled. Seller and buyer exchange offers through authenticated APIs. Checkout accepts only a server-recognized accepted offer and validates the negotiated price; bargaining never changes the catalogue base price.

## Order tracking and support

Buyer can view backend order/payment/fulfilment status, delivery information and eligible tracking data. The UI must not fabricate location, progress or ETA. Buyer can raise an issue and view return/refund status. Delivery handover OTP is shared only at physical handover and must not be exposed in general order views.

## Returns and refunds

Return eligibility is determined by backend policy and order state. Buyer requests a return for eligible items; seller reviews, records received quantity/condition and performs the external refund. KU records the workflow and evidence but does not independently settle or fund the seller's refund.

## Daily Help booking

1. Buyer browses active Daily Help services and pricing.
2. Buyer selects a locality, professional availability slot, scheduled start and requested duration.
3. Backend validates the service, slot and booking constraints, then creates the booking and reserves the slot transactionally.
4. Buyer sees assigned professional and booking lifecycle status.
5. Professional starts the service with the start OTP and completes with the completion OTP. An authorized admin override requires a recorded reason.
6. Booking and professional earnings/dashboard are derived from persisted backend state.

## Daily Help lifecycle

```mermaid
sequenceDiagram
  participant Buyer
  participant API as Spring Boot
  participant DB as Oracle
  participant Pro as Professional
  Buyer->>API: Select service, slot, start time and duration
  API->>DB: Validate and reserve slot + create booking transactionally
  API-->>Buyer: Booking confirmation
  Pro->>API: Start booking + OTP
  API->>DB: Verify OTP and transition to IN_PROGRESS
  Pro->>API: Complete booking + OTP
  API->>DB: Verify OTP and transition to COMPLETED
  API-->>Buyer: Updated booking state
```

## Buyer privacy and client-side behavior

Saved addresses are account-scoped. Client-only recently viewed/favourites/saved-list features remain local where implemented; they are not automatically cross-device synchronized. Backend ownership and privacy controls apply to all persisted buyer data.

## Related references

[End-to-end flows](ALL-FLOWS-END-TO-END.md) · [API](API.md) · [Database](DATABASE.md) · [Security](SECURITY-AND-COMPLIANCE.md)


## Optional order-tracking sponsorship

The Buyer order-tracking page supports one optional first-party sponsored card. It is configured only through Buyer Vercel project variables, is shown below order progress and delivery information, and must be clearly labelled Sponsored. It is not a general ad-management or billing platform. See [tracking sponsor configuration](TRACKING-SPONSOR-SETUP.md).


## Buyer portal navigation and screen parity

The Buyer portal exposes persistent Shop, Daily Help, Orders, Account and Help destinations in a mobile-first bottom navigation that respects the device safe area. Orders, profile, saved addresses, Daily Help history and support remain within the existing account workflows. The Shop destination retains catalogue search, categories, product details, seller comparison, bargaining, favourites/saved lists, cart and checkout. The tracking page continues to own seller-direct payment status, issue reporting, returns, order adjustments, live map and delivery/pickup status.

The navigation is presentation-only: it does not change authentication, session, OTP, order placement, seller-direct payment, refund, financial, or Daily Help booking semantics. See [UI refactor parity matrix](UI-REFACTOR-PARITY-MATRIX.md) for the component-level inventory.
