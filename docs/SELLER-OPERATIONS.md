# Seller operations — current functionality

## Seller onboarding and activation

1. Seller starts registration and verifies the contact channels required by current admin OTP configuration.
2. Seller enters owner/store identity, address/locality, business details, operating hours and agreement acceptance.
3. Seller uploads applicable compliance/business documents.
4. Backend validates file type, size and content signature; documents are stored privately and malware-scanned.
5. Seller application/lead appears in the Admin CRM for review, notes, follow-up and request-for-information.
6. Admin verifies documents and manually approves/activates the seller. OTP success or document upload alone does not activate the store.

Seller registration drafts are associated with the authenticated user. Seller records and private documents are always scoped by server-side identity and admin permission.

## Seller workspace

The seller portal supports:
- Store profile, locality/service area, opening status and business information.
- Product catalogue, category, description, image, MRP, selling price, discount, stock and unit.
- Purchase invoice upload, OCR-assisted candidate extraction and manual entry.
- Active order management, acceptance/preparation/fulfilment, payment status and customer issues.
- Seller UPI/payment destination and seller-recorded payment confirmation/refund decisions.
- Complaints, response and resolution workflow.
- Return eligibility, seller decision, receipt quantity/condition and refund evidence.
- Financial order summaries, commercial terms, statements and invoice/ledger history where configured.

Backend owns stock, price, seller ownership, order state, payment state, return state and financial calculations. The browser is not authoritative.

## Seller workspace loading

The Seller portal shell and navigation remain available immediately. Overview, orders, inventory, payments, returns, complaints, purchase invoices and billing workspaces are loaded on demand when their tab is selected, with a shared accessible loading state. This code-splitting optimization does not change routes, API calls, authorization, seller ownership checks, order actions, payment/refund behavior, OCR processing or billing calculations.

## Purchase invoice OCR and product entry

```mermaid
flowchart TD
  UP[Seller uploads JPG / PNG / PDF] --> VAL[Type, signature, 5 MB limit, seller scope, duplicate hash]
  VAL --> AV[ClamAV scan]
  AV -->|CLEAN| STORE[Store original invoice privately in Oracle]
  AV -->|Infected / unavailable / unknown| FAIL[Reject or quarantine; fail closed]
  STORE --> PDF{PDF?}
  PDF -->|Embedded text| TXT[Extract locally with PDFBox]
  PDF -->|Scanned PDF| VISION[Render up to 10 pages and call Google Vision if configured]
  PDF -->|Image| VISION
  VISION --> CAND[Heuristic candidate product lines]
  TXT --> CAND
  VISION -->|No key / provider unavailable| MANUAL[Manual review and entry]
  CAND --> REVIEW[Seller reviews / edits / skips / adds lines]
  MANUAL --> REVIEW
  REVIEW --> CONFIRM[Seller confirms quantity, MRP and selling price]
  CONFIRM --> CATALOG[Create catalogue items / stock through backend]
```

- Google Vision is optional and backend-only: `APP_SELLER_INVOICE_VISION_API_KEY` or legacy `SELLER_INVOICE_VISION_API_KEY`.
- ClamAV is required for document scanning. Missing configuration, timeout or indeterminate scan result fails closed.
- PDF embedded text is extracted locally. Scanned PDFs render at most ten pages for Vision.
- OCR is a suggestion, not an accounting or inventory authority. Seller confirmation is mandatory before product/stock changes.
- The first inventory path supports whole-number quantities; do not treat it as fractional-weight inventory support.

## Seller commercial terms and billing

Seller commercial terms are effective-dated and may be commission, subscription or hybrid. The seller can view current terms, ledger and subscription statements. Commission accrual/reversal and prepaid/credit adjustments are backend records. Buyer product payment remains seller-direct; KU does not deduct commission automatically from buyer payment. Monthly commercial statement history now shows total, paid, credit-note amount, debit-note amount and net outstanding separately. Statement PDFs retain the commercial-statement classification; debit notes do not rewrite the original statement.

Admin reconciliation and commercial statements are separate from seller statutory tax invoices. Seller PDF statements are commercial statements, not GST invoices. Tax/fee configuration remains subject to approved legal/accounting decisions. The invoice email outbox exposes status; PENDING does not mean delivered.

## Complaints and seller suspension

Buyer issues/complaints are visible in a separate seller workflow. Seller can respond and resolve. Admin controls the unresolved-complaint threshold and can review history. Reaching the configured threshold suspends the seller from receiving new orders until unresolved issues are resolved. The current seeded threshold is five; the active admin setting is authoritative.

## Returns and refunds

Buyer raises a return against eligible order items. Seller reviews and approves/declines, records received quantity/condition and refund evidence. Delivery partner may claim eligible pickup/handover jobs. Because buyer payment is seller-direct, seller funds and executes the refund externally; KU stores status and references, not bank settlement proof.

## Authorization and data handling

Seller identity is resolved from the authenticated session. Never accept a seller ID from the browser as proof of ownership. Private documents are not public assets. Never log OTPs, provider credentials, customer contact details or invoice contents unnecessarily.

## Related references

[End-to-end flows](ALL-FLOWS-END-TO-END.md) · [API](API.md) · [Database](DATABASE.md) · [Financial and order commerce](FINANCIAL-AND-ORDER-COMMERCE.md) · [Security](SECURITY-AND-COMPLIANCE.md)
