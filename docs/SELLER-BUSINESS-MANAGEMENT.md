# Seller Business Management

## Product principle
KuraliUpdates is designed for local shops. Seller workflows should be mobile-first, guided, low-jargon and reversible. The seller remains the source of truth for purchase quantity, MRP and selling price. OCR never publishes inventory by itself.

## Purchase bill workflow (V54 + V55 + V56)
1. Seller uploads a JPG/PNG/PDF bill from the authenticated seller portal.
2. Backend validates MIME allow-list, file signature and 5 MB limit, computes SHA-256, and rejects duplicate uploads for that seller.
3. Original bill is stored in a seller-owned Oracle BLOB row. Invoice queries always scope by authenticated seller ID.
4. JPG/PNG are sent to Google Cloud Vision when `SELLER_INVOICE_VISION_API_KEY` is configured. PDFs first use local embedded-text extraction; scanned PDFs render up to ten pages for Vision OCR when the key is configured. If OCR is unavailable, the seller uses manual review.
5. OCR text is converted into best-effort candidate lines. OCR does not reliably infer quantity, unit or MRP; these values must be reviewed by the seller.
6. Seller can skip non-product lines, add manual lines, and confirm quantity, MRP and selling price.
7. Discount percentage is calculated from MRP and seller selling price. Confirmed lines are added to seller catalogue only after explicit seller action.
8. Invoice and line states remain auditable in `SELLER_PURCHASE_INVOICES` and `SELLER_PURCHASE_INVOICE_ITEMS`.

### OCR configuration
Set `SELLER_INVOICE_VISION_API_KEY` in Render backend environment. Keep the key server-side; never expose it in Vercel/frontend variables. Also configure `CLAMAV_HOST` (and optionally `CLAMAV_PORT`, `CLAMAV_TIMEOUT_MS`) for the ClamAV service. Invoice uploads fail closed with HTTP 503 when the scanner is unavailable or not configured; infected files are rejected. Google Cloud Vision billing, quotas, data-processing terms and retention must be reviewed before enabling for production sellers. Without the key, manual entry remains available.

### Current constraints
- Scanned PDF OCR is limited to the first ten pages per upload to bound image processing and Vision API cost. PDFs without an embedded text layer require the Vision key; otherwise they remain in manual-review mode.
- OCR row parsing is heuristic; it must be treated as suggestions only.
- This first flow creates new catalogue products. Existing-product matching, barcode lookup, weighted/decimal inventory posting, multi-pack conversion and purchase-cost history are future improvements.
- The first inventory posting path requires whole-number stock quantities. Do not use it for fractional weights until unit-aware inventory is implemented.
- Invoice malware scanning is enforced through ClamAV and fails closed. Define invoice retention, deletion, backup and access-audit controls before production rollout.

## Seller commercial terms
- `SELLER_COMMERCIAL_TERMS` stores effective-dated COMMISSION, SUBSCRIPTION or HYBRID terms; later plan changes append a new effective date rather than overwriting older effective-date rows; an existing row for the same date can be corrected.
- V54 deliberately does not assign a default commission. Sellers remain `AWAITING_ADMIN_CONFIGURATION` with no commission accrual until an admin sets a custom plan and effective date. V56 adds effective-date history and enforces one terms row per seller/effective date. Admin configures the custom rate, plan and monthly fee through `PUT /api/v1/admin/sellers/{sellerId}/commercial-terms`.
- Seller can view terms at `GET /api/v1/sellers/me/commercial-terms` and current ledger rows at `GET /api/v1/sellers/me/commission-ledger`.
- Commission is accrued once after an order is delivered and paid. When a seller records the actual external refund for a return, a proportional negative commission reversal is added using the return ID as its idempotency reference.
- A monthly job issues invoices on the first day of each month (Asia/Kolkata) for active SUBSCRIPTION/HYBRID terms with a positive monthly fee. Admin can manually generate/retry a period, list invoices and record an external payment reference. The payment record offsets the subscription ledger charge; the platform does not debit or collect money automatically.
- Sellers can view their subscription invoice history and commission/subscription ledger in the seller portal.
- Customer payments remain seller-direct. KuraliUpdates does not collect or deduct seller commission from buyer payments.

## Production gates
- Rehearse V54, V55 and V56 on an isolated Oracle database and verify BLOB upload, duplicate handling, commission idempotency, multiple return reversals, subscription invoice uniqueness, payment-reference uniqueness, rollback and migration recovery.
- Configure and test Google Vision using synthetic invoices; verify low-confidence/incorrect OCR handling.
- Finalize invoice retention, deletion, backup and access-audit controls before real invoice upload is enabled.
- Add product matching and unit-aware stock before enabling broad grocery inventory migration.
- Validate commission basis and return proration against the final seller agreement and GST/accounting policy.
- Have Indian CA/legal review subscription/commission invoicing, GST treatment and seller agreement terms.


## OCR accuracy and document classification — 30 November 2026
- Camera capture and existing photo/PDF selection are separate seller actions.
- OCR candidates must appear below a recognizable item/particulars table header and contain quantity, rate and amount columns.
- POS/restaurant receipt signals (table, covers, waiter and thank-you receipt wording) classify the document as a sales receipt and produce zero inventory candidates.
- Business identity, GST/VAT identifiers, contact details, invoice metadata, tax summaries and grand totals are not product rows.
- OCR candidates remain suggestions only; seller review and explicit confirmation are still required. Generic descriptions remain a manual-review decision.
- API errors parse common Spring error payload shapes and provide readable status-specific guidance, especially after server errors.
- The uploaded example is represented by synthetic OCR text tests only; the original image is not committed.
