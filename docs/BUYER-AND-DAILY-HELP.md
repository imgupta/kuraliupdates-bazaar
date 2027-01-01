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
6. The provider dashboard summarizes stored estimates for completed bookings.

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

### Buyer discovery · local validation

On narrow screens, focusing the catalogue field expands it by 16 CSS pixels. The clear control is 44 × 44 CSS pixels, up from 24 × 24. Reduced motion disables the width transition. The existing product matcher still prioritizes in-stock matches and shows up to six suggestions. Daily Help uses its own search without product suggestions.

Use Up or Down to move through matches, Enter to use the highlighted title, Escape to dismiss suggestions while retaining the query, or Tab to leave the input. Tapping a match applies its title. Clearing returns focus to the field. The search control adds no history storage or network request.

The synthetic component fixture in e2e/local/buyer-search.spec.ts checks touch, keyboard and reduced-motion behavior in Chromium at 320, 390, 768 and 1280 CSS pixels. Full portal integration, physical phone keyboards, Safari and assistive technology still need device checks.

The Online Shop and Daily Help controls share a sticky header with search, preventing overlap when content is short. Each button exposes its pressed state. Changing modes clears the query and moves a single indicator using the shared motion duration and easing. Reduced motion switches it immediately. Selecting the same mode preserves the query. Category and text filtering use in-memory products. No loading state is inferred from an empty product array.

Chromium fixture checks cover Tab and Space, query retention and clearing, indicator alignment and unchanged search bounds after mode switches at 320, 390, 768 and 1280 CSS pixels. These measurements apply to the header only.

### Mobile catalogue and cart controls

The shop dock opens the basket in one action and labels its amount as an estimate. Checkout confirms the total. The adjacent order shortcut tracks the latest active order. Navigation keeps its quantity badge without repeating a payable amount. At heights below 640 CSS pixels, the marketplace header scrolls with the catalogue so price and stock can be read together with quantity controls.

Keyboard quantity updates retain focus when the Add button and stepper replace one another. Clearing an empty search resets the category, price limit and stock filter while preserving locality and sort order. An empty catalogue does not establish whether a network failure occurred.

Local Chromium coverage in `e2e/local/buyer-shortcuts.spec.ts` uses synthetic context and the actual buyer portal, commerce hook, product cards and basket. At 320, 390 and 1280 CSS pixels the quantity controls grew from 32 to 44 pixels and 18 pixels of dock overlap became a 5-pixel gap. This does not verify authenticated checkout, physical devices, field performance or real offer redemption.

### Provider availability recovery

The provider dashboard only shows an empty schedule after a successful empty list for the selected professional and date. Changing dates hides previous actions immediately. Unavailable or mismatched results disable edits until **Retry availability** obtains the selected schedule. Retry reads the list only.

While an availability change is pending, the date and time controls are locked. The dashboard reads the schedule again after success or failure, including a lost response. Check that schedule before trying another change. The in-page guard prevents duplicate taps within the mounted dashboard. It does not establish cross-tab idempotency or replace server ownership, overlap or active-booking checks.

### Provider work status and booking estimates

The dashboard checks nearby jobs, assigned bookings and completed estimates separately after profile verification. Only a valid empty list means no jobs. An unavailable assigned list hides active actions until the provider's bookings can be verified. The available list accepts only unassigned SEARCHING jobs. A malformed estimate summary is unavailable, while numeric zero is displayed as reported. The server continues to calculate the totals.

A 401 prompts sign-in and a 403 prompts an active-role check. Retry dashboard and Refresh request current data without resubmitting any booking, OTP or status action. Scheduled refresh remains unchanged. These checks supplement server ownership checks and do not grant permission to perform an action.

### Provider claim and arrival

Accept Job, I'm on the way and I've arrived share the booking request guard with start and completion. The portal checks the booking ID, provider ID and expected status before acknowledging an update. If a response is uncertain, the portal refreshes the workspace without repeating the write. Check the refreshed assignment before retrying.

Only the assigned jobs feed supplies customer details. A confirmed claim can disappear from nearby jobs before the assignment appears in history. Refresh if delayed. Within the mounted session, lagging reads cannot restore an accepted listing, undo a confirmed arrival step or reopen cancelled or completed jobs. Empty history still displays as empty. The portal retains terminal status by provider and booking ID across those reads without caching customer details. The server still checks availability, locality, ownership and allowed transitions.

### Provider start OTP

Submit the customer code once after arrival. Start and completion share a per-booking request guard. Different bookings can progress independently, regardless of response order. A failed or uncertain start triggers a read-only refresh, never an automatic OTP resubmission. Check current status before retrying because the server counts invalid attempts.

The start response must match the booking and provider and supply IN_PROGRESS with a valid start timestamp. During the mounted session a lagging pre-start status cannot reopen that OTP form after a confirmed start. Elapsed time uses the last valid server start timestamp if a later history response omits it. Full reloads still rely on server history.

### Provider completion and timer recovery

OTP and audited override share a per-booking pending guard. A matching provider, booking and COMPLETED response stops the timer immediately. A later IN_PROGRESS history row cannot reopen that confirmed timer within the mounted session. Elapsed time alone never confirms completion.

An uncertain result triggers a read-only workspace refresh. Check the booking status before retrying. The client never automatically resubmits completion. Local Chromium tests use intercepted responses, including lost responses and lagging history. Authenticated staging, device behavior and recovery after a full reload still require verification.

### Privacy before assignment

For an authenticated professional's own profile, GET `/daily-help/professionals/{professionalId}/jobs/available` returns a list of `DailyHelpAvailableJobResponse` previews. Each contains only `id`, `serviceId`, `serviceName`, `locality`, `scheduledStart`, `requestedHours`, `estimatedTotal` and `status`. The dashboard discards additional fields from older responses. The server update is required for network privacy.

After successful assignment, the accept response and the provider's assigned bookings include buyer contact and address details. Neither provider response reveals start or completion codes. Buyer and admin views retain their existing contracts.

### What a completed booking proves

The existing provider `/earnings` route retains its response fields. `lifetime` sums stored `estimatedTotal` values on COMPLETED bookings. `today` sums those with a completion timestamp since server-local midnight. `completedBookings` counts the completed rows. Cancellation excludes a booking from these totals. Service completion and cancellation alone establish neither collection nor refund.

The approved model calls for platform collection, a 10% commission and provider payouts. This summary contains no verified collection, deduction, refund or transfer records. Do not calculate a net amount from it. Settlement needs a booking-linked payment and payout source, approved monetary basis and rounding, cancellation/refund treatment, and duplicate-safe reconciliation before any paid balance can be shown.

Separate precision risk: the service accepts 15-minute increments but V1 and the entity map REQUESTED_HOURS to one decimal place. A duration of 1.25 hours cannot be represented exactly. Verify deployed column precision, historical evidence and scheduling behavior before any forward correction. Do not infer original durations from rounded values.
