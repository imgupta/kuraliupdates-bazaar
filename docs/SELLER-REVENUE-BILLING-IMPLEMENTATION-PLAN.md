# Seller Revenue, Billing & Prepaid Balance — Implementation Plan

**Scope:** Seller-side commercial billing only. This document is the implementation authority for the seller revenue/billing workstream.

## 1. Goals

Build a mobile-first seller billing experience and admin-configurable billing system that makes every amount payable to KuraliUpdates transparent.

The seller must be able to answer, at any time:
- What did KuraliUpdates charge me for each customer order?
- What is the platform fee for that order?
- What is the commission for that order?
- What other charges (subscription, AI usage, campaign adjustments, taxes/credits) were applied?
- How much have I paid in advance (prepaid credit)?
- How much has been consumed from prepaid credit?
- How much do I currently owe KuraliUpdates?
- Which invoices/payments are pending, verified, overdue or disputed?

Preserve seller-direct customer payments. KuraliUpdates does not collect buyer funds, deduct seller fees from buyer payments, or auto-debit the seller's bank account.

## 2. Existing repository foundation

The repository already contains:
- Effective-dated `SELLER_COMMERCIAL_TERMS` with COMMISSION, SUBSCRIPTION and HYBRID pricing models.
- Admin endpoint `PUT /api/v1/admin/sellers/{sellerId}/commercial-terms`.
- Seller endpoints for current commercial terms, subscription invoices and commission ledger.
- `SELLER_COMMISSION_LEDGER` commission accrual and return-reversal logic.
- `SELLER_SUBSCRIPTION_INVOICES` monthly subscription billing and admin recording of externally received payment references.

Extend and integrate these capabilities. Do not create a parallel commission ledger or duplicate subscription invoices. Existing customer payments and seller refunds remain seller-direct.

## 3. Per-order seller charge transparency (new explicit requirement)

Add a per-order financial breakdown to seller order detail and seller billing ledger. For each order, show separate, named line items where applicable:
1. **Platform fee** — the configured seller-side platform fee associated with that customer order.
2. **Commission** — commission calculated from the configured commission basis and effective rate.
3. **Other order charges/credits** — only when configured and supported by the ledger.
4. **Tax** — separately shown only where tax treatment has been reviewed/configured.
5. **Order total payable to KuraliUpdates** — sum of applicable seller-side charges less credits.

Do not conflate a buyer-facing fee with a seller payable. Inspect the existing order DTOs, checkout calculations, seller commercial terms and ledger before implementation. Identify whether the existing “customer order platform fee” is buyer-paid, seller-paid or merely displayed. Preserve its current accounting semantics; do not charge the same fee twice. If a seller-side platform fee is not currently persisted as an attributable order charge, add an explicit admin-configurable charge rule and immutable per-order snapshot before displaying or accruing it. Do not infer fee amounts from the order total.

Seller order UI:
- Show a “KuraliUpdates charges” section inside each order detail.
- Show platform fee and commission as separate rows, with rates/bases where relevant.
- Show total order charges and the status (unbilled, included in invoice, paid from prepaid balance, partially covered, outstanding, reversed/credited).
- Link each row to its ledger entry and invoice.
- Keep buyer payment amount and seller proceeds visually separate from platform charges.

## 4. Seller prepaid balance / account credit

Implement a seller prepaid account ledger. This is a credit balance funded by payments the seller makes in advance; it is not buyer money, escrow, or an automatic bank debit.

Required seller summary:
- Total prepaid amount ever received.
- Available prepaid balance now.
- Amount consumed against charges.
- Pending top-ups/payment submissions.
- Total outstanding amount owed to KuraliUpdates.
- Net account position, clearly labelled (credit available versus payable).

Admin controls:
- Configure allowed top-up methods and instructions (UPI/bank transfer initially).
- View seller top-up submissions and uploaded proof.
- Verify, reject or request more information.
- Add an auditable manual credit/debit adjustment with mandatory reason and admin actor.
- View the complete prepaid ledger and reconciliation.

Seller controls:
- View UPI/bank transfer instructions.
- Submit top-up amount, transaction/UTR reference and optional proof.
- View pending/verified/rejected status.
- View prepaid balance and all movements.

Balance application policy:
- Admin-configurable whether verified prepaid credit automatically offsets eligible seller charges or requires manual application.
- Never use unverified top-ups.
- Never allow a negative available prepaid balance.
- Apply credits deterministically to eligible charges/invoices, oldest due first by default, with ledger references.
- Support partial coverage: e.g. ₹500 prepaid against ₹800 due leaves ₹300 outstanding.
- Refund/charge reversal after prepaid application must restore the corresponding seller credit or reduce outstanding according to the original settlement path.
- Prevent duplicate top-up credits by unique transaction reference/idempotency key.
- A payment received directly by a seller from a buyer must never be counted as prepaid funds to KuraliUpdates.

## 5. Admin-configurable pricing and offers

Admin can configure effective-dated seller-specific or plan-default terms:
- Commission model/rate and commission basis.
- Platform fee model/rate/fixed amount and charge basis, if applicable.
- Subscription amount and billing frequency.
- AI service prices and billable event definitions.
- Tax settings after CA review.
- Effective dates, enable/disable state and seller overrides.

Offer campaigns:
- Fixed or percentage discount.
- Explicit 100% discount / ₹0 offer.
- Original price displayed with strikethrough and offer price displayed as ₹0.
- Start/end date, duration/billing cycles, eligibility, seller cap, first-time-only option, auto-apply/coupon mode.
- Pause/resume/terminate and redemption audit.
- Snapshot offer and discount on each invoice/charge. Changes to a campaign must not rewrite issued invoices.
- A 100% discount creates a traceable zero-value charge/credit and no payable amount for that discounted component.

## 6. Consolidated seller billing

Consolidate eligible charges into monthly invoices, while retaining real-time per-order charge visibility:
- Per-order platform fee and commission ledger entries.
- Subscription charges.
- Billable AI usage.
- Other admin-enabled seller charges.
- Campaign discounts and credits.
- Applicable taxes and credit notes.

Invoice generation must be idempotent. Issued invoices are immutable; corrections use credit/debit notes or adjustment entries. Each invoice contains seller billing identity, invoice number/date, period, line item descriptions, rates/bases, original prices, discounts, tax breakup, total, credits applied, prepaid amount applied, remaining due and due date.

Seller can view/download PDF invoices and receipts. Notify in-app when invoice is issued, payment is due, top-up is verified/rejected and payment is reconciled. Email may supplement in-app notifications.

## 7. Payment workflow

Initial release uses externally completed UPI/bank transfers:
1. Seller sees payable balance and payment instructions.
2. Seller transfers funds and submits UTR/reference and optional proof.
3. Admin verifies payment.
4. Verified payment becomes prepaid credit or settles a specified invoice according to seller/admin selection.
5. Ledger and invoice statuses update transactionally.
6. Seller receives confirmation and a downloadable receipt.

No payment gateway, escrow, buyer-payment deduction or automatic bank debit is introduced in this phase.

## 8. Mobile-first UI

Seller portal sections:
- Billing overview: outstanding amount, available prepaid credit, total prepaid received, charges this month, recent invoices.
- Per-order charge breakdown: platform fee, commission, bases/rates, total and settlement status.
- Transactions: charge, payment, top-up, prepaid application, reversal and adjustment history.
- Invoices: amount, due date, paid/part-paid/overdue/zero-value status, PDF download.
- Add prepaid balance: payment instructions and transaction proof submission.
- Plans & offers: active plan, price, campaign, strikethrough regular price, discounted price and expiry.

Use responsive card layouts, large touch targets, readable amounts, clear status labels, no dense horizontally scrolling financial tables, and test 360px, 390px and 430px widths.

Admin portal:
- Seller revenue dashboard.
- Pricing plans and seller-specific terms.
- Platform fee/commission configuration.
- Offer campaigns.
- Invoice list and PDF preview.
- Prepaid top-up verification and account ledger.
- Payment reconciliation and audit history.

## 9. Data model direction

Reuse `SELLER_COMMERCIAL_TERMS`, `SELLER_COMMISSION_LEDGER` and `SELLER_SUBSCRIPTION_INVOICES` where appropriate. Introduce new Flyway migrations only after auditing current schema and all existing order/charge/payment paths.

Likely new tables (final names/columns determined during code audit):
- Pricing plan headers/items if reusable plans are needed.
- Offer campaign and redemption records.
- Platform-fee rule/effective-dated configuration if no existing source of truth exists.
- Per-order charge snapshots/ledger entries for platform fee and other charges.
- Seller prepaid account ledger (append-only).
- Seller top-up/payment submissions and private proof metadata.
- Consolidated billing invoice headers/items.
- Invoice settlement/allocation records linking prepaid credits and payments to charges/invoices.
- Billing audit records.

Use decimal monetary types, immutable references, unique idempotency constraints, seller ownership checks and transactional ledger updates. Do not store a mutable balance as the only source of truth; derive/reconcile it from append-only entries or maintain a transactionally updated cached balance with reconciliation.

## 10. Backend/API work

Admin endpoint families:
- Pricing plans and seller commercial terms.
- Platform fee rules and commission settings.
- Offer campaign CRUD and seller eligibility.
- Seller invoice generation/list/detail/PDF.
- Prepaid top-up verification/rejection.
- Manual adjustment with reason and audit.
- Seller account ledger and reconciliation.
- Payment instruction configuration.

Seller endpoint families:
- Billing overview and account position.
- Per-order charges and charge history.
- Invoices and PDF download.
- Prepaid balance and ledger.
- Top-up submission and status.
- Current pricing plan and campaign offers.
- Payment receipts.

All seller IDs must be resolved from authenticated identity. All admin mutations require admin authorization and audit metadata. Never trust client-supplied charge amounts or balances.

## 11. Accounting and business rules

- Keep buyer-facing platform fee separate from seller-side fees.
- Confirm whether an existing platform fee is buyer-paid or seller-paid before changing accounting.
- Commission accrues only under existing eligible order state/payment conditions and uses the effective terms applicable to the order.
- Preserve proportional commission reversals for confirmed refunds.
- Charge entries, prepaid receipts, allocations, reversals and adjustments are immutable and idempotent.
- Seller outstanding = eligible posted charges + taxes - credits/verified payments allocated - prepaid allocations, with invoice-level and account-level reconciliation.
- Available prepaid = verified prepaid receipts + credit restorations - applied allocations - approved withdrawals/refunds.
- Do not count pending payment submissions as funds.
- Do not silently auto-suspend sellers for overdue invoices in this release.
- CA/legal review is required for GST invoicing, platform fee characterization, credit notes, seller contracts and applicable e-invoicing requirements before live billing.

## 12. Implementation groups (one consolidated PR)

1. Audit current order DTOs, checkout fee calculation, seller charge display, ledger, invoices, notifications and admin UI. Produce a field-to-source mapping; identify all existing charges and prevent duplicates.
2. Update this documentation and architecture/API inventory.
3. Add Flyway schema for platform fee snapshots, prepaid ledger/top-ups, invoice consolidation/allocations and campaign data as required.
4. Implement pricing, effective-dated rules and offer campaigns.
5. Implement per-order platform-fee/commission attribution and seller order-detail display.
6. Implement prepaid top-ups, admin verification, ledger and balance application.
7. Implement consolidated invoice engine, PDF and receipts.
8. Implement seller mobile billing screens and admin billing screens.
9. Implement notifications and reminders.
10. Add migration, service, API, security, idempotency, accounting reconciliation, responsive UI and E2E tests.

## 13. Acceptance criteria

- Seller sees each customer order's platform fee and commission separately.
- Seller can see the fee basis/rate, charge total and invoice/settlement state per order.
- Seller dashboard accurately shows prepaid received, available credit, credit consumed, outstanding amount and pending top-ups.
- Verified prepaid credit can be allocated according to admin policy; pending top-ups never reduce debt.
- Admin can configure rates, fee rules, campaigns and prepaid behavior without code changes.
- 100% campaigns visibly show struck-through regular price and ₹0 offer price.
- Consolidated invoices reconcile to all underlying ledger entries and prepaid allocations.
- No duplicate charges, top-ups, invoice issuance or credit application on retries.
- Buyer payment semantics and seller-direct settlement remain unchanged.
- Seller cannot access another seller's billing data or proof documents.
- All billing and admin actions are auditable.
- CI passes; isolated Oracle migration/recovery and staging verification are completed before enabling real seller billing.


## 14. Initial source audit findings (30 November 2026)

The initial source inspection confirms:
- `SellerCommercialLedgerService` currently accrues a commission ledger entry for eligible delivered/paid orders and creates proportional reversal entries for confirmed seller-recorded refunds.
- `SELLER_COMMISSION_LEDGER` is currently the source for the seller's commission/subscription activity display. The current seller purchase-invoice workspace shows plan terms, subscription invoice rows and recent ledger entries; it does not yet present a per-order charge statement or prepaid account.
- The existing `SELLER_SUBSCRIPTION_INVOICES` flow issues monthly subscription invoices and lets Admin record an externally received payment reference. This is not yet a general seller prepaid wallet/top-up workflow.
- The architecture and end-to-end flow documentation describe platform commission/platform fee accounting, but the initial source search did not establish a separate persisted seller-side per-order platform-fee amount or a dedicated platform-fee ledger entry.
- Therefore, do not assume the buyer-facing checkout platform/delivery fee is the seller's platform fee. The implementation audit must inspect checkout calculations, order schema/DTOs, seller agreement and admin fee configuration to map each amount and its payer. Existing commission must not be duplicated under a second platform-fee label.
- Until that mapping is proven, per-order seller statement must expose only amounts supported by persisted ledger/configuration; a new platform fee can be enabled only after an Admin-configured rule and immutable order-level snapshot are added and its payer/accounting semantics are approved.

This source audit is a discovery checkpoint, not proof that every checkout/fee code path has been exhaustively reviewed.

## 12. Implementation progress (2026-11-30)

### Implemented on feature branch
- Added Oracle migration V57 for seller prepaid top-up submissions and an append-only prepaid credit ledger, with unique transaction-reference and top-up idempotency constraints.
- Added seller-scoped billing summary and top-up submission APIs. Pending submissions do not enter the prepaid ledger.
- Added root-admin-only top-up queue and verify/reject API. Verification adds one prepaid credit ledger entry; rejection requires a reason.
- Added a mobile-responsive Seller "Billing & prepaid" workspace showing commission ledger rows with basis/rate, prepaid received/consumed/balance, outstanding platform ledger amount, and top-up history.
- Added an Admin "Seller billing & prepaid verification" screen.
- Added a dedicated regression test file and registered it in CI.
- Preserved the existing seller-direct buyer payment flow. Buyer delivery fees are explicitly excluded from seller payable calculations.

### Not yet complete — do not treat this PR as production-ready
- The repository has no existing persisted seller-side platform fee. V57 does not invent one. Admin-configurable platform fee rules and immutable per-order snapshots still need implementation.
- Per-order commission visibility is currently in the billing ledger; the Seller order-detail card has not yet been integrated.
- Prepaid credit is recorded and reconciled, but invoice allocation/consumption (oldest due first, partial allocation, reversal restoration) is not yet implemented. The displayed consumed amount remains zero until that workflow exists.
- Consolidated monthly invoices across commission, platform fee, subscription and other charge types, invoice PDFs/receipts, invoice corrections/credit notes, and invoice-to-prepaid allocation remain outstanding.
- Campaigns, zero-value promotional invoices, AI usage pricing, tax configuration, UPI/bank instructions management, proof upload, request-more-information status, manual adjustments, and notification/reminder delivery remain outstanding.
- No migration has been run against staging or production, no live charges have been activated, and no deployment has been performed.

The pull request must remain draft until the remaining items are implemented, migrations and services are tested, CI is green, and tax/accounting treatment is reviewed.


## 13. Follow-up implementation update (2026-11-30)

Additional implementation on PR #458:
- V58 adds effective-dated seller-side platform-fee rules and immutable order-level snapshots. No default rule is inserted; fees accrue only when an admin explicitly configures a seller's rule and an eligible paid/delivered order is processed.
- Seller billing summary now reconciles commission/reversal, platform fee, subscription invoice, consolidated invoice outstanding, and remaining prepaid balance. Buyer delivery fee remains excluded.
- Seller Orders workspace now fetches the authenticated billing summary and displays accrued commission/platform-fee entries on active order detail and completed order rows.
- V59 adds consolidated monthly invoices and immutable source-linked invoice lines, plus prepaid allocation records.
- Monthly invoice generation is admin-only and restricted to closed months. It consolidates unbilled commission, commission reversals and platform fees. Unbilled credits are carried forward until offset by a positive invoice.
- Verified prepaid top-ups trigger oldest-due-first allocation, with partial invoice settlement and auditable debit/allocation rows.
- Seller can view monthly invoice status and download a seller-scoped PDF accounting statement. PDF clearly states pre-tax / not a GST invoice.
- Admin can trigger monthly invoice generation from the billing screen.
- The full frontend checks and CI focused backend regressions passed on the tested commit; full backend build and E2E were still running at the latest check. Subsequent PDF changes require the current head's checks to finish.

### Remaining scope / launch blockers
- Tax/GST configuration and calculation require CA-approved tax treatment; current invoices are deliberately pre-tax with zero tax.
- Invoice credit notes, void/correction workflow and immutable adjustment ledger are not yet implemented.
- Top-up proof upload and request-more-information state, and admin-configurable UPI/bank instructions/QR are not yet implemented.
- Seller campaign/offer system, zero-value promotional invoices, AI usage pricing, and billing notifications/reminders are not yet implemented.
- Add Oracle-backed migration and transactional integration tests for top-up concurrency, invoice source uniqueness, partial allocation, reversal carry-forward and seller IDOR.
- Run Oracle migration in staging only after explicit approval; no staging or production migration/deployment has been run.
