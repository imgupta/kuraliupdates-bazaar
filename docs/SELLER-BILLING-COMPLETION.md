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
