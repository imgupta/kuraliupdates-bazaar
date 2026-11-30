# Seller billing and reconciliation — functional reference

**Status (1 December 2026):** PR1–PR4 financial capabilities are merged (#463, #467, #470, #471). This document retains billing operations and implementation boundaries. Where earlier notes below say reconciliation, credit-note balance adjustment or prepaid restoration are future work, the later PR3/PR4 sections supersede those historical statements. V67/V68 are source migrations; Oracle application is not verified.

## Implemented in this PR
- Private seller top-up proof storage in Oracle BLOB with PDF/JPEG/PNG signature checks, 5 MiB limit, SHA-256 digest and seller ownership scoping.
- Admin-managed UPI/bank payment instructions. New records are inactive unless explicitly enabled; sellers can read active instructions only.
- Top-up review states for information requests and seller resubmission, while preserving the existing PENDING/VERIFIED/REJECTED status contract.
- Auditable admin prepaid credit/debit adjustments, with mandatory reason, actor, ledger reference and a guard against negative prepaid balances.
- Separate invoice credit-note records. Original issued invoices are not rewritten.
- Tax profile schema defaults to unapproved.
- Seller campaign definitions default to DRAFT and are not connected to checkout price calculations.
- AI usage ledger records idempotent request IDs and quantities without assigning a tariff.
- Billing notification outbox supports idempotent event keys and retry scheduling.

## Explicitly gated / not activated
- No UPI/bank coordinates are seeded. Admin must enter and verify company-owned payment instructions.
- No GST rate or tax amount is inferred. CA approval is required before tax computation or GST invoice claims.
- Campaign definitions do not affect buyer checkout until checkout pricing snapshots and applies a reviewed campaign.
- AI usage metering has no tariff and is not yet invoiced.
- Outbox persistence does not mean email/SMS delivery; a provider worker and delivery verification are still required.
- PR4 implements idempotent invoice credit notes, net outstanding recalculation and append-only restoration of prepaid amounts previously allocated to the credited invoice. Admin reconciliation/reporting and seller-period statement workflows are implemented in PR3/PR4. Do not rewrite original invoices or allocation rows.
- Seller UI now displays active company payment instructions, uploads payment proof, and supports seller resubmission when information is requested.
- Admin UI now manages company payment instructions, lists/downloads private proofs, requests additional information, records prepaid adjustments, and issues separate credit notes.
- Admin proof download is access-controlled and sent as an attachment with `Cache-Control: no-store`. Malware scanning and safe inline preview are not included; downloaded proof must be independently verified.
- Credit notes remain separate records; they do not reduce issued invoice balances or allocate to future invoices until a reviewed reconciliation workflow is implemented.
- Tax profile, campaign and AI usage tables are foundations, not end-to-end monetization features.

## Migration and rollout
- Additive Flyway migration V66.
- Do not apply V66 to shared staging or production without explicit repository-owner approval.
- Validate Oracle DDL, BLOB round trips, locking, duplicate requests and transaction rollback on an isolated schema before shared staging rollout. CI compile/tests are not a substitute for Oracle acceptance.
- No company payment coordinates are populated by code. Admin activation is an explicit manual step after independent verification.

## G1 financial contract checkpoint

See [Order Financial Contract](ORDER-FINANCIAL-CONTRACT.md) for charge separation, approval metadata, rounding, invoice document types, disabled flags and twelve open CA/business decisions. Existing seller-direct payment, prepaid top-up, invoice and proof flows are unchanged. Product GST remains seller tax; commission GST remains separate from KU commission revenue; seller platform fee remains distinct from buyer platform fee. No endpoint or billing behavior is added in G1.

## PR3 implementation checkpoint — seller reconciliation and selected-period statements

- Admin-only seller directory search and seller-scoped order reconciliation read immutable `ORDER_FINANCIAL_SNAPSHOTS`, `ORDER_FINANCIAL_COMPONENTS`, commission ledger rows and seller order charges. Order detail exposes snapshot hash, component/rule references and source ledger records.
- Admin can preview a selected seller's closed monthly statement without mutation, then issue that seller's statement. Issuance is serialized by seller row lock and protected by the existing unique `(SELLER_ID, PERIOD_START)` constraint; existing invoices are returned on replay.
- Statement source selection is bounded to the requested month. The legacy batch action now delegates to the same seller-period implementation rather than sweeping every older unbilled source into the selected month.
- The PDF remains explicitly a **commercial seller billing statement, not a GST/tax invoice**. No GST rate, taxability, statutory invoice status or new charge is inferred. Seller-direct customer payment is unchanged.
- Invoice issuance writes an idempotent `SELLER_INVOICE_ISSUED` outbox event. Repository audit found no email provider worker or verified provider configuration; the event therefore remains `PENDING`, and the API/UI explicitly report that email has **not** been sent. No delivery success is claimed.
- No new migration, Oracle operation, staging mutation or deployment is included. Tax activation and statutory invoice issuance remain disabled pending CA/legal approval.


### PR3 tax and delivery clarification

The statement preview and PDF report tax as **not assessed**, not as a zero tax rate or exemption. The legacy invoice header stores a numeric `TAX_AMOUNT` field, but its default zero is not a legal/tax determination. The commercial statement is pre-tax and must not be represented as a statutory GST invoice. The invoice outbox event remains pending; no email has been sent or verified.


### PR4 reporting, reversal and prepaid restoration checkpoint

- Admin financial report separates product GMV, KU net commission revenue, seller platform charges, invoices billed/paid, issued credit notes, outstanding after credits, verified seller top-ups, prepaid allocations/restorations and seller-reported refunds.
- Product GST remains seller tax and is excluded from KU revenue. Buyer platform-fee and delivery revenue recognition remain unresolved pending approved supplier/tax classification. Unassessed tax is never reported as zero-rated/exempt.
- Confirmed seller return refunds append commission reversal rows. Unavailable-item refund completion also appends a proportional commission reversal using only the removed product value; delivery-fee refund is excluded from commission basis. Reversal references are idempotent and cumulative reversal is capped at original commission.
- Admin credit-note issuance requires an idempotency key. It restores only prepaid amounts previously allocated to that invoice, through linked append-only prepaid CREDIT entries. Invoice paid amount and outstanding are reconciled after restoration; issued credit notes are deducted from net outstanding and future prepaid allocation.
- Seller-reported external refunds remain labelled as seller-reported, not independently verified. Admin-recorded provider references are also not independently verified by KU and are not KU cash outflow. Buyer-to-seller payments remain direct.
- Admin refunds require an explicit product-only commission basis (enter zero only for delivery/other-only refunds), bounded by the order's captured commission basis. Historical admin refunds with NULL basis remain unknown and block further product refund requests until reconciled. Admin and seller refund workflows lock the order and reject overlapping open/recorded refund paths.
- V68 is included as an additive migration for nullable admin-refund product commission basis. It has not been applied to staging/production; no tax activation or deployment-side database operation is included.


### PR4 reversal timing and seller platform-fee boundary

- For unavailable-item refunds completed before commission accrual, the first commission accrual subtracts the seller-reported removed product value from the captured net basis. If commission was already accrued, a linked proportional reversal is appended instead. This prevents both missed reversals and double reversal.
- Percentage seller platform-fee basis is reduced for unavailable-item refunds completed before charge accrual. The existing V64 charge table only permits non-negative `PLATFORM_FEE` rows and has no reversal source. No post-accrual seller platform-fee reversal is inferred; that remains subject to an approved commercial policy and a future append-only schema design. Admin invoice credit notes remain the correction route for already-billed seller charges.


### PR4 admin refund timing

New admin order refund requests require an explicit product-only `COMMISSION_REFUND_BASIS` in V68. Admins enter the product amount excluding GST and delivery; delivery/other-only refunds explicitly use zero. Blank basis is rejected. Requests are serialized on the order and blocked while seller returns/adjustment refunds are already open; seller return/adjustment creation is also blocked while an admin refund is open. On processing, an existing commission accrual receives a linked reversal. If processing happens before commission accrual, the first later accrual subtracts the stored basis. This avoids both missed and duplicate commission reversals. The external payment-provider refund remains an admin-recorded event; KU does not claim to verify the provider transaction independently.
