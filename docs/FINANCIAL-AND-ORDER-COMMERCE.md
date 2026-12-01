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
