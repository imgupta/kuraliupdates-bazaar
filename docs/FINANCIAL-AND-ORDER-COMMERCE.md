# Financial and order commerce — current contract

## Money flow and ownership

- Grocery buyer product funds are paid directly to the seller. KuraliUpdates does not collect, pool, escrow, net or auto-debit those funds.
- Product GST relates to the seller's product supply and is not KU revenue.
- KU commission principal and GST on KU commission are separate components.
- Seller platform fees, buyer platform fees, delivery charges, subscriptions and other service charges are distinct financial components with separate payer/supplier/beneficiary treatment.
- Delivery supplier, collector, beneficiary and revenue-recognition treatment must not be inferred until approved business/legal configuration exists.
- Missing or unapproved configuration is UNCONFIGURED/UNRESOLVED, not a zero rate, exemption or permission to charge.

## Order-time financial record

Backend calculates and persists an immutable financial snapshot and its components at order time. Buyer/seller summaries and admin reconciliation/reporting read those stored values. Historical orders without a snapshot are not silently reconstructed from current prices/rates. Corrections use linked append-only adjustments, reversals, credit notes or prepaid-ledger entries; do not edit the original snapshot.

All financial calculations use decimal arithmetic and INR currency precision. Browser totals and client-supplied rates/rule IDs are not authoritative.

## Seller commercial billing

Seller commercial terms are effective-dated and may use commission, subscription or hybrid models. Commission accrual, subscription invoices, prepaid top-ups, seller billing invoices, allocations, adjustments, credit notes and ledger reversals are represented as persisted records with idempotency and audit boundaries.

Admin can reconcile seller/order amounts, preview and issue commercial statements, generate PDF statements, inspect notice/outbox status and produce financial reports. Seller can view own financial summaries and statements under session-derived ownership.

**Document classification:** seller PDF statements are commercial statements, not GST tax invoices. An email outbox PENDING state is not delivery confirmation.

## Admin reconciliation, configuration and notes (PR3 source state)

- Admin seller reconciliation provides a seller-scoped date range, order/payment/invoice filters, all-period summary aggregates, order-level snapshot/component/ledger detail, read-only issue detection and CSV export across all matching pages.
- Issue detection reports missing snapshots, tax status requiring review, unconfigured commission basis and order-total mismatches. It is diagnostic only: no historical backfill or automatic correction occurs.
- Seller-period commercial statement preview is read-only. Seller-specific issuance remains idempotent. The existing batch generation action remains a separate confirmed admin operation.
- Admin seller tax-profile versions, tax rules, buyer platform fee, seller platform fee, KU legal/tax profile and delivery classification authoring creates a new DRAFT record with reason/evidence and actor attribution. Seller tax-profile versions are stored separately from the legacy current-profile projection. Seller platform fee writes no longer accept an active flag; an effective-date duplicate is rejected rather than overwritten. V69 classifies pre-existing V64 rows as LEGACY_ACTIVE or LEGACY_INACTIVE without changing their active behavior or marking them newly approved; all new seller platform fee rules default inactive and require separate review. Approve/reject decisions are separately audited. Approval never activates the rule. No new tax/fee rule is enabled by PR3. Existing V64 seller platform-fee rules retain their pre-PR3 active/inactive state and are visibly marked LEGACY_ACTIVE/LEGACY_INACTIVE; they are not represented as newly CA-reviewed.
- The current persisted schema supports FIXED and PERCENTAGE buyer fee drafts; TIERED is rejected until its rule/tiers persistence is implemented. Delivery supplier model SELLER_SUPPLIED is rejected because it is not in the current V67 database constraint.
- Invoice headers now explicitly classify commercial statements versus statutory tax invoices and carry a NOT_ASSESSED tax status. Invoice lines have nullable tax-component fields. Current generation still issues only commercial statements; it does not calculate GST or issue a statutory invoice.
- Credit notes remain linked to the original invoice and restore previously allocated prepaid through ledger credits. Commercial debit notes are separate append-only records, idempotent per invoice/key, and change the outstanding balance without rewriting the original statement.
- The invoice notice outbox remains a durable queue contract. The repository has Resend OTP delivery code, but PR3 does not establish a billing email worker or prove the billing sender/provider is configured in the hosted environment. Billing email therefore remains NOT_ENABLED; PENDING is not sent/delivered.

## Refunds and returns

Seller executes the external buyer refund because the buyer paid the seller directly. KU records the seller's decision/reference and the related return/refund/financial reversal. A seller-entered provider reference is not independent proof of bank settlement. Commission reversals use the recorded eligible basis; historical null commission basis means unknown, not zero.

## Tax and activation boundary

The code contains draft tax/legal profile and fee configuration models, immutable snapshots and reporting structures. Do not assume draft configuration is approved, active or applied to checkout. Do not enable GST or platform/delivery fee behavior without explicit CA/legal approval, effective-dated rules, seller/customer disclosures and a reviewed invoice classification.

## Key persisted financial concepts

- Order financial snapshots and components
- Seller commission ledger and commercial terms
- Seller platform fee rules and order charges
- Seller billing invoices, invoice lines and allocations
- Prepaid top-ups, ledger, proofs and payment instructions
- Billing adjustments, credit notes and debit notes
- Tax/legal profile drafts, approval state and configuration audit
- Refund commission basis and linked reversals

See [API](API.md), [Database](DATABASE.md), [Seller operations](SELLER-OPERATIONS.md) and [end-to-end flows](ALL-FLOWS-END-TO-END.md) for implementation boundaries.


## Source-level flow and financial invariants (6 December 2026)

### Buyer order and payment

- Single-seller and multi-seller checkout have separate controller paths. Multi-seller checkout creates seller-owned suborders tied by a checkout-group identifier; the group is not a combined seller ledger or one shared payment settlement.
- Browser sends an idempotency key and correlation ID. The server remains authoritative for order IDs, seller ownership, item price, stock, discount, negotiated offer, delivery eligibility and persisted financial components.
- Buyer product funds move directly to the seller. A UTR/payment reference is buyer-submitted evidence; seller decision/refund records are operational evidence and not independently verified bank settlement.
- Product GST, KU commission and tax on KU commission, platform charges, delivery charges and seller commercial fees are separate concepts. Their payer/supplier/beneficiary/tax treatment must come from approved persisted configuration, not assumptions based on a UI label.

### Snapshot, ledger and correction

- Snapshot-capable order paths copy effective-dated seller commercial terms and applicable seller platform fee rule into `ORDER_FINANCIAL_SNAPSHOTS`. A later rule change must not rewrite that order-time record.
- Paid-order commission accrual and platform-fee accrual use snapshots first. Legacy fallbacks remain for orders without a snapshot; their coverage and safety have not been proven by a live database query.
- Refund commission reversal is a separate negative ledger row. Item unavailability, refund destination, refund processing, credit/debit note and prepaid allocation are separate records/events.
- Seller billing invoice/statement generation uses eligible unbilled source rows and source identity to avoid duplicate billing. Preview is read-only; issuance is a separate mutation. Prepaid credits are allocated oldest-due-first under seller-level serialization.
- Seller subscription invoices, seller commercial statements and customer order receipts are different document/transaction types.
- Current seller statement tax status is NOT_ASSESSED. No statutory GST tax invoice generation or current GST calculation should be inferred from nullable tax-component columns or draft tax rules.

### Admin configuration workflow

1. Admin submits a draft rule with reason/evidence and actor attribution.
2. The draft is persisted and audited with its configuration type and effective-date constraints.
3. Approval/rejection is a separate decision action and audit record.
4. Approval does not itself activate a rule; active state and applicable order-time selection are separate.
5. Current persisted contract supports FIXED and PERCENTAGE buyer platform fee drafts. TIERED is rejected until tiers persistence exists. SELLER_SUPPLIED delivery supplier model is rejected by the current V67 constraint.
6. Existing legacy V64 seller platform-fee rules retain their historical active/inactive behavior and are identified as legacy. New seller platform fee rules default inactive pending separate review.

### What must not be claimed

No live Oracle row counts, historical snapshot coverage, actual bank settlement, seller payment confirmation, GST/CA approval, statutory invoice issuance, external email delivery or production financial correctness was verified by this repository source review.

## PR 527 staging candidate — fixed buyer fees

Approval remains distinct from activation. V79 expands the V69 audit action check only for buyer-fee activation and deactivation and preserves the append-only trigger. No rule is seeded or activated. Validate on an isolated Oracle copy before rollout, including historical constraints, new events, duplicate activation, changed quotes and seller-direct reconciliation. For rollback deactivate via the audited action before reverting code. Retain the expanded audit check and history.

A positive multi-store platform fee blocks preview and placement until its charging unit is approved. No ₹2 amount is hardcoded. Only explicit fixed per-order fees can be enabled. Single-store pickup has no delivery charge or rider compensation for a trip that did not occur. It uses the same approved buyer fee rule as single-store delivery.

The candidate defaults `ku.buyer-fee.activation-enabled` to false. Keep it disabled. Inspect any already active Oracle rows before rollout. V79 must be validated on an isolated copy. On partial DDL failure inspect the old and new constraints before proceeding.

### Seller remittance and refund accounting

New BUYER_FEE_V1 snapshots use the immutable buyer fee rather than copying historical seller fee terms. On completed and paid orders, the seller owes KU the positive fee collected from the buyer. The snapshot ID is the idempotent charge key in SELLER_ORDER_CHARGES. Existing invoice collection and prepaid accounting apply. Historical charges stay intact. Accrual and reversal reporting does not establish tax classification.

A confirmed full fee refund records the original snapshot in V80 BUYER_FEE_REFUNDS. It prevents subsequent accrual, removes unbilled exposure or links a credit note when already invoiced. V81 separates buyer fee refunds from delivery in seller adjustments. Partial item removals retain the fee. All-items-unavailable adjustments return the remaining paid balance, including the original fee. Seller-fault rider compensation remains governed by the existing delivery policy.

Validate V79–V81, billing races, paid/unpaid refunds, credit notes, reconciliation and recovery on isolated Oracle before rollout. Keep the audit trail and invoice history on rollback. Do not run an older billing reader against reversed charges without reconciliation.
