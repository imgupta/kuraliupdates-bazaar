# Unified seller charges — source verification and PR A/B status

**PR A:** #501 merged to main as `e2cd350487a9aa334eab64d50fc8b6e77b6eb7be`; Render deployment was confirmed live and Flyway reported schema version 75.  
**PR B:** seller credit collection/enforcement implementation is in progress on `billing/pr-b-seller-credit-enforcement`.  
**PR B baseline:** `e2cd350487a9aa334eab64d50fc8b6e77b6eb7be` (7 December 2026).  
**Verification boundary:** PR B source changes are not yet CI-verified or deployed. No staging/production migration has been executed.

This document records the existing implementation before the unified charges work. It does not certify shared-staging Oracle migration state, provider configuration, settlement or legal/tax treatment.

## 1. Existing delivery fee calculation

### Single-seller checkout

`backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/OrderService.java` calculates a seller-specific free-delivery threshold (fallback ₹499) and a seller base fee (fallback ₹35) at lines 358–360. This path does not apply the admin-configured per-kilometre fee. It uses `SellerEntity.minOrderForFreeDelivery` and `SellerEntity.baseDeliveryFee`.

### Multi-seller checkout

The same service calculates a combined route charge at lines 150–195 using `DeliveryConfigurationService.customerBaseFee()`, `customerPerKmFee()`, and the route distance from `GoogleRoutesService`. It allocates the total to seller orders proportionally by subtotal, assigning the final remainder to the last seller order so allocations reconcile to the checkout charge.

**Finding:** Single- and multi-seller checkout currently use different delivery-fee paths. Seller free-delivery thresholds are applied in the single-seller path; the multi-seller path applies a combined route calculation instead.

## 2. Buyer direct-payment amount

`backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerDirectPaymentService.java` snapshots `order.getTotalAmount()` into `ORDER_SELLER_PAYMENTS.EXPECTED_AMOUNT` when creating UPI instructions and updates that amount when checkout totals change (lines 135–140 and 154–157).

**Finding:** The order delivery fee is included in the buyer's seller-direct UPI expected amount. The funds remain buyer-to-seller; KU does not collect product funds.

## 3. Existing rider payout snapshots and persisted routes

`DeliveryService.java` currently:
- For an individually claimed order, snapshots configured `RIDER_BASE_PAYOUT` (fallback ₹45) plus distance multiplied by `RIDER_PER_KM_PAYOUT` (fallback ₹22), lines 85–105.
- For a combined seller checkout, calculates one group payout from the configured base and route distance, stores it on the first child order and stores zero on the other children, lines 130–178.
- At delivery completion, totals the order payout snapshots and records completion; the source also supports a legacy fallback where a snapshot is absent (around lines 320–375).

V70 adds route-capacity settings. V71 creates `DELIVERY_ROUTES`, `DELIVERY_ROUTE_ORDERS` and `DELIVERY_ROUTE_STOPS` to persist operational route membership and ordered stops.

**Finding:** Persisted route projections are operational routing records. They do not constitute a rider payout ledger. A route can contain independently completed buyer orders; the existing checkout-group payout snapshot is not proof that all orders on a persisted route share one financial payout.

## 4. Existing product commission accrual

`SellerCommercialLedgerService.accrueCommission` returns unless the order is `PAID`. It reads the immutable order snapshot's effective commission terms when available, otherwise uses the legacy effective-date lookup. It accrues only for commission/hybrid pricing models, computes INR amounts using `BigDecimal`, and inserts a unique commission row only once (source file lines 20–95).

Delivery completion invokes this accrual after marking COD paid; UPI must be seller-confirmed paid. `SellerDirectPaymentService` also retries accrual when a seller confirms payment after an order has already reached a completed/delivered state (around lines 225–245).

**Finding:** Commission accrual is currently payment-dependent and has a later-payment retry path. PR A must not change this trigger without explicit approval.

## 5. Existing seller billing, subscription and allocation

- V63–V66 and related billing migrations establish seller prepaid balances/ledger, top-ups, invoices, invoice lines, allocations, adjustments and proofs.
- `SellerBillingInvoiceService` bills commission, commission reversals and seller platform-fee rows as separate unbilled line types (around lines 177–197).
- Prepaid allocation locks the seller row and allocates to issued invoices in due-date order (around lines 208–250).
- `SellerSubscriptionBillingService` creates monthly subscription invoices for effective seller commercial terms with subscription/hybrid pricing and a positive monthly fee; duplicate invoice creation is ignored idempotently.

**Finding:** Existing subscription invoicing and prepaid allocation exist. These should be reused rather than duplicated.

## 6. Existing billing enforcement

The current seller order transition path validates seller ownership, legal status transitions and UPI payment confirmation before readiness. No PREPAID/POSTPAID billing-mode, minimum-balance or credit-exposure gate was found in the inspected order-acceptance path.

**Finding:** Existing prepaid balance and invoice allocation are not order-acceptance enforcement.

## 7. Existing platform-fee configuration

- V64 creates legacy seller-side platform-fee rules and `SELLER_ORDER_CHARGES`, constrained to `PLATFORM_FEE`.
- V67 creates `BUYER_PLATFORM_FEE_RULES` and immutable buyer financial snapshot columns/components.
- V69 adds review/audit fields. New buyer-fee drafts are inactive and unapproved by default.
- `OrderFinancialSnapshotService` and `OrderFinancialSnapshotCalculator` capture buyer financial snapshots. The current snapshot calculator returns buyer platform fee as zero in the inspected path.
- The current commercial ledger still contains a seller-side platform-fee accrual path for legacy rules/snapshots.

**Owner decision for this work:** Platform fee is exclusively buyer-facing, collected directly by the seller and payable by the seller to KU. Seller charges are product commission (admin-configurable; an explicitly configured 0% is valid) and monthly subscription. New seller platform-fee charging must not be created. Historical seller platform-fee records remain immutable and must not be rewritten.

## 8. Seller delivery-charge component and rider payout ledger

No dedicated seller delivery-charge receivable component was found in the inspected schema. V64's `SELLER_ORDER_CHARGES` only permits `PLATFORM_FEE`. V67's delivery classification is a review/classification record, not a seller delivery-charge ledger.

No append-only rider payout ledger was found. Current rider compensation is represented by `ORDERS.RIDER_PAYOUT_SNAPSHOT`, its timestamp and delivery-agent cumulative earnings fields.

## 9. Confirmed owner policy for PR A

1. Admin configures delivery base charge and per-kilometre charge.
2. Use one unified distance/route-based calculation for single- and multi-seller checkout.
3. Seller configures the free-delivery threshold. A buyer-visible free-delivery benefit does not erase the seller's delivery-charge liability.
4. The buyer-visible delivery fee is paid directly to the seller. The seller owes the full calculated delivery charge to KU.
5. KU delivery commission is deducted from the delivery charge; the remainder is the rider payout. Do not add a second payout on top.
6. Product commission is admin-configurable per seller. Explicit 0% is valid; absent configuration is `UNCONFIGURED`, not 0%.
7. Monthly subscription is a separate admin-configurable seller charge.
8. COD remains available. The COD cash-custody condition is WARN-only; do not disable COD or invent a custody/remittance flow.
9. For seller-caused cancellation after confirmed rider pickup, the buyer receives a full refund of the seller-direct amount paid. The seller is charged only the rider payout; seller delivery charge and KU delivery commission are cancelled. The rider payout is never reversed.
10. Preserve buyer-to-seller product payment semantics, auth/OTP rules and immutable historical snapshots.
11. Statements remain commercial statements with tax `NOT_ASSESSED`. Do not implement GST/statutory tax invoices/TCS/TDS or activate tax rules.
12. Flyway changes are additive. Do not reset shared staging or rewrite applied migrations.

## **Rider payout decision (owner-confirmed 6 December 2026):** No separate minimum payout floor. Rider payout is always expected to be positive because the configured base delivery charge is materially higher than KU's delivery commission. Implement the formula as `rider payout = seller delivery-charge liability − KU delivery commission`; validate the configured commission so the result cannot be zero or negative. Do not add a rider top-up or independent minimum payout.

10. Items intentionally not assumed

- Delivery commission has no default rate. It must remain `UNCONFIGURED` until explicitly configured; the admin simulator must show sample delivery charge, KU commission and rider share.
- Product commission accrual remains on the existing delivered-and-paid trigger until an explicit change is approved.
- No minimum rider payout floor is used; the positive payout invariant comes from the delivery-charge/commission configuration and must be validated.
- Buyer-caused failed-delivery liability/reversal treatment remains unresolved; do not invent it.
- Billing grace policy belongs to PR B and remains subject to owner confirmation.
- COD WARN is distinct from billing WARN-ONLY.
- No email provider is to be wired for billing notices without approval.

## 11. Staging evidence boundary

Source migrations observed through V71. Source inspection does not prove whether V70/V71 or future migrations are applied to shared staging. No shared-staging migration, reset or deployment was performed as part of this verification.

## 12. PR A implementation on the feature branch

The following implementation has been added on `charges/pr-a-policy-accrual`; it is not merged and has not yet been validated by the repository's CU workflow.

- V72 adds immutable delivery-economics columns to `ORDERS`, a nullable `DELIVERY_CONFIGURATION.KU_DELIVERY_COMMISSION_RATE`, a seller delivery-charge ledger and a rider payout ledger. The migration is additive and does not rewrite historical orders or ledger entries.
- Standalone checkout now calculates the global delivery tariff from a server-derived Google Routes distance, falling back to the existing server-side approximate route calculation and then to the base charge. Client-supplied distance is discarded before pricing.
- Multi-seller checkout uses the combined route tariff and deterministic subtotal allocation with the final seller receiving the paise remainder. Each seller's free-delivery threshold applies to the buyer-facing fee only; the seller-funded delivery liability remains allocated even when the buyer fee is zero.
- Checkout snapshots seller delivery liability, the explicitly configured KU commission rate, KU commission and rider payout. The commission rate is nullable and stays `UNCONFIGURED`; an explicit 0% is distinguishable from a missing rate. Rates must be below 100%, and configured rider payout must remain strictly positive.
- Admins can explicitly configure the commission through `POST /admin/financial-configuration/delivery-commission` with `rate`, `changeReason` and `evidenceReference`. The operation is admin-only and audited. The GET financial-configuration response exposes the current rate/status.
- At OTP-verified delivery, seller delivery liability is appended idempotently to `SELLER_DELIVERY_CHARGE_LEDGER`.
- V73 adds nullable `DELIVERY_PAYOUT_LEDGER.ROUTE_ID` and a unique `(ROUTE_ID, ENTRY_TYPE)` key without rewriting historical payout rows.
- V74 extends the existing seller billing invoice-line source-type check constraint to accept `DELIVERY_CHARGE` and `DELIVERY_REVERSAL`; the migration discovers and replaces the original inline constraint without depending on an environment-specific generated name.
- Configured rider payout is deferred until every order associated with the persisted `DELIVERY_ROUTES` route is delivered. One payout ledger row is written for the route, anchored to a deterministic order ID, and the agent earnings/trip total is credited once. An incomplete route accrues no configured rider payout yet.
- Orders whose delivery commission rate was unconfigured at checkout retain the pre-existing payout path; no rate is invented.
- Seller delivery-charge entries and reversals are included as distinct unbilled lines in seller monthly billing previews/statements, and therefore flow through the existing invoice issuance and prepaid-allocation process. This remains a commercial statement, not a statutory tax invoice.

### PR A limitations still requiring resolution/review

- A seller cancellation submitted after the order is in PICKED_UP is now system-classified as SELLER_FAULT_CANCELLED_AFTER_PICKUP. The order is cancelled without restoring already-picked-up inventory. For confirmed seller-direct UPI, the system opens or upgrades the refund request to the complete expected payment amount; a seller cannot reject this mandatory seller-fault refund. The seller must execute the external transfer through the existing refund workflow and provide its actual reference. The system never marks the refund completed automatically. COD orders have no collected payment to refund.
- Seller delivery-charge liability and KU delivery commission are not accrued for this seller-fault cancellation. Instead, an append-only RIDER_PAYOUT_ONLY seller ledger entry records the affected order's snapshotted rider payout. That entry is included in seller billing statements. The rider payout is retained and never reversed.
- Route payout eligibility now treats DELIVERED and SELLER_FAULT_CANCELLED_AFTER_PICKUP as payout-eligible terminal order states. A configured route payout is recorded once when every route order is in one of those terminal states; the seller-fault path credits rider earnings if it closes the route. Legacy payout snapshots remain supported.
- This automatic classification covers the deterministic seller cancellation event after rider pickup. Other subjective failure causes (for example damaged/wrong goods reported by a buyer) are not automatically inferred without a corresponding verified issue/evidence event and remain outside this lifecycle change.
- Buyer-caused failure treatment remains unresolved by owner policy; no reversal is invented.
- Route-level payout and seller billing integration have been implemented on this branch but still require the repository's full CU checks and review. Historical per-order payout rows remain untouched.
- Product commission retains the existing delivered-and-paid trigger and payment-confirmation retry path. No tax behavior, tax invoice, TCS or TDS behavior is activated.
- The legacy rider payout remains the operational fallback for orders whose commission rate was not configured when placed. The new ledger is not backfilled for historical orders.
- CU checks, migration execution, staging state and deployment have not been claimed or performed. The repository's pull-request workflow is the validation gate.



## PR B — seller credit collection and acceptance enforcement

V76 introduces:
- PREPAID-by-default seller policies; POSTPAID requires explicit administrator approval.
- Configurable minimum prepaid balance, postpaid credit limit, invoice due days and grace days.
- Global OFF/WARN_ONLY/ENFORCE gate seeded WARN_ONLY.
- Persisted, seller-scoped credit notices and append-only policy/enforcement audit.
- Manual administrator pause/unpause with mandatory reason/evidence; no automatic seller suspension.
- Seller-row locking for new acceptance checks, top-up verification/allocation and invoice allocation.

Exposure is computed from the existing commission/reversal, seller platform-fee, seller delivery-liability, prepaid and invoice sources. PREPAID exposure is unbilled charges less verified prepaid balance. POSTPAID exposure adds unpaid invoices before subtracting verified prepaid balance. Both are floored at zero.

The gate runs only for PLACED → ACCEPTED_BY_SELLER. WARN_ONLY records notices without blocking. ENFORCE rejects a new acceptance when the seller's configured policy is breached. Already accepted orders continue through fulfilment. Seller-direct buyer payments are unchanged.

The policy and notice APIs are documented in `docs/API.md`; schema intent and the isolated-Oracle rehearsal requirement are in `docs/DATABASE.md`. PR B remains unverified until the full CI suite passes on its exact head SHA. No shared staging migration, reset or manual Render deployment is part of this work.
