# Seller billing completion — PR implementation notes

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
- Credit notes are stored separately and do not yet reduce the seller billing summary or allocate against future invoices. Reconciliation UI/workflow remains a follow-up.
- Proof upload stores private BLOB data; an admin proof-preview/download UI and malware scanning are not yet included. Do not treat a stored proof as verified payment.
- Top-up info-request/resubmit endpoints are available, but seller/admin UI wiring remains outstanding.
- Tax profile, campaign and AI usage tables are foundations, not end-to-end monetization features.

## Migration and rollout
- Additive Flyway migration V66.
- Do not apply V66 to shared staging or production without explicit repository-owner approval.
- Validate Oracle DDL, BLOB round trips, locking, duplicate requests and transaction rollback on an isolated schema first.
- Existing V57–V59 behavior is unchanged.
