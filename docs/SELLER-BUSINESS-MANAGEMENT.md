# Seller Business Management

## Product principle
KuraliUpdates is designed for local shops. Seller workflows should be mobile-first, guided, low-jargon and reversible. The seller remains the source of truth for purchase quantity, MRP and selling price. OCR never publishes inventory by itself.

## Purchase bill workflow (V54)
1. Seller uploads a JPG/PNG/PDF bill from the authenticated seller portal.
2. Backend validates MIME allow-list, file signature and 5 MB limit, computes SHA-256, and rejects duplicate uploads for that seller.
3. Original bill is stored in a seller-owned Oracle BLOB row. Invoice queries always scope by authenticated seller ID.
4. JPG/PNG can be sent to Google Cloud Vision when `SELLER_INVOICE_VISION_API_KEY` is configured on the backend. PDF and unconfigured OCR remain manual-review.
5. OCR text is converted into best-effort candidate lines. OCR does not reliably infer quantity, unit or MRP; these values must be reviewed by the seller.
6. Seller can skip non-product lines, add manual lines, and confirm quantity, MRP and selling price.
7. Discount percentage is calculated from MRP and seller selling price. Confirmed lines are added to seller catalogue only after explicit seller action.
8. Invoice and line states remain auditable in `SELLER_PURCHASE_INVOICES` and `SELLER_PURCHASE_INVOICE_ITEMS`.

### OCR configuration
Set `SELLER_INVOICE_VISION_API_KEY` in Render backend environment. Keep the key server-side; never expose it in Vercel/frontend variables. Google Cloud Vision billing, quotas, data-processing terms and retention must be reviewed before enabling for production sellers. Without the key, manual entry remains available.

### Current constraints
- PDF text extraction/OCR is not implemented yet.
- OCR row parsing is heuristic; it must be treated as suggestions only.
- This first flow creates new catalogue products. Existing-product matching, barcode lookup, weighted/decimal inventory posting, multi-pack conversion and purchase-cost history are future improvements.
- The first inventory posting path requires whole-number stock quantities. Do not use it for fractional weights until unit-aware inventory is implemented.
- Malware scanning of invoice uploads and retention/deletion controls need a dedicated follow-up before production rollout.

## Seller commercial terms
- `SELLER_COMMERCIAL_TERMS` stores per-seller COMMISSION, SUBSCRIPTION or HYBRID terms.
- V54 seeds existing sellers at the previously discussed 1% commission baseline. Admin can override rate, plan, monthly fee and effective date through `PUT /api/v1/admin/sellers/{sellerId}/commercial-terms`.
- Seller can view terms at `GET /api/v1/sellers/me/commercial-terms` and current ledger rows at `GET /api/v1/sellers/me/commission-ledger`.
- `SELLER_COMMISSION_LEDGER` is a ledger schema only in this milestone. Order completion accruals, cancellation/return reversals, subscription billing, seller invoices and settlement reminders are not yet wired.
- Customer payments remain seller-direct. KuraliUpdates does not collect or deduct seller commission from buyer payments.

## Production gates
- Rehearse V54 on an isolated Oracle database and verify BLOB upload, duplicate handling, rollback and migration recovery.
- Configure and test Google Vision using synthetic invoices; verify low-confidence/incorrect OCR handling.
- Add malware scanning and data retention controls before real invoice upload is enabled.
- Add product matching and unit-aware stock before enabling broad grocery inventory migration.
- Wire commission accrual only to the authoritative completed/paid seller order event, with idempotency and reversal entries for cancellations/returns.
- Have Indian CA/legal review subscription/commission invoicing, GST treatment and seller agreement terms.
