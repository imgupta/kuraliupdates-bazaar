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
- Billing adjustments and credit notes
- Tax/legal profile drafts and approval state
- Refund commission basis and linked reversals

See [API](API.md), [Database](DATABASE.md), [Seller operations](SELLER-OPERATIONS.md) and [end-to-end flows](ALL-FLOWS-END-TO-END.md) for implementation boundaries.
