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

The Seller portal is served at `/seller`. Its navigation groups the existing workflows into Home (Overview), Orders (All orders and Returns & refunds), Products (Inventory, Add/Edit product, Purchase bills and Discounts), Customer issues, and Store & support (Store settings, Billing & prepaid, Payments & refunds and Buyer chats). The selected workspace is persisted in session storage where browser storage is available; the default entry is Overview. These labels and tab IDs are UI navigation only and do not grant access or alter backend authorization.

The Seller header, product form and operational workspaces are isolated in focused components. A shared workspace loader provides an accessible pending state and catches lazy-chunk failures with a reload recovery action. Store settings is a separate workspace for availability, shop address and payments navigation; the parent Seller feature retains mutation handlers. Discounts is a separate workspace for seller bill discount rules; the parent Seller feature retains API validation and persistence callbacks. Buyer chats is a separate lazy-loaded bargaining inbox; opening a conversation still uses the existing negotiation modal and APIs. The Overview highlights orders awaiting acceptance, orders awaiting pickup, low stock and out-of-stock products. Orders provides search/status filters and the existing seller lifecycle/payment/adjustment actions. Inventory provides stock filters and product create/edit/remove actions. Purchase bills retains invoice upload, OCR/manual review and seller-confirmed inventory posting. Payments, returns, complaints and billing remain separate workspaces. All eleven workspaces load on demand with an accessible loading state and a chunk-error recovery boundary; the workflows and API clients are unchanged. The header and product form are extracted from the portal shell. Responsive layouts use single-column mobile forms, larger-screen grids, wrapping action controls and minimum-width safeguards. Visible keyboard focus and reduced-motion styles are provided by the Seller design-token layer.

For an order already in `PICKED_UP`, the seller can cancel from the Orders workspace. The backend automatically classifies this seller-originated cancellation as `SELLER_FAULT_CANCELLED_AFTER_PICKUP`, does not restore stock already handed to the rider, opens a full refund request for a confirmed seller-direct UPI payment, and records only the seller's rider-payout liability. The seller must still execute the external refund and provide its actual transaction reference; this mandatory seller-fault refund cannot be rejected, and the platform never marks it completed on the seller's behalf. The rider payout is retained and never reversed. This specific classification is event-driven; buyer reports of wrong/damaged/expired goods are not automatically inferred without a verified issue/evidence event.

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


## Seller billing credit policy (PR B)

- New sellers and sellers without an explicit credit-policy row use PREPAID by default. The default minimum prepaid balance is ₹0; no seller is automatically paused.
- POSTPAID is unavailable unless an administrator explicitly approves it with a recorded reason and evidence reference. The administrator configures its credit limit and due/grace days.
- PREPAID exposure is unbilled seller charges less verified prepaid balance, floored at zero. POSTPAID exposure adds unpaid invoices before subtracting verified prepaid balance.
- Only admin-verified top-ups become prepaid credit. Pending submissions do not reduce exposure. Verification and order acceptance serialize on the seller record so concurrent activity cannot spend or assess the same balance independently.
- The global gate starts in WARN_ONLY. OFF disables automatic warnings/enforcement; WARN_ONLY persists notices and allows acceptance; ENFORCE can reject only a new PLACED → ACCEPTED_BY_SELLER transition when the seller breaches their configured policy.
- Accepted orders are not interrupted by a later credit-policy change. No automatic seller suspension or automatic cancellation is performed.
- An administrator may manually pause new order acceptance. Pause/unpause and policy changes require a reason/evidence reference and are audited.
- Seller notices are available only through the authenticated seller's own credit-notice API. Sellers cannot request another seller's notices or policy.
- The Seller Billing & prepaid workspace displays persisted credit/top-up notices and allows the authenticated seller to mark an individual notice as read. It continues to show the existing billing ledger, top-up workflow and commercial statements.
- Admin Seller Billing exposes seller credit assessment and policy controls for PREPAID/POSTPAID, minimum balance, credit limit, due/grace days and manual pause. The global OFF/WARN_ONLY/ENFORCE gate is changed only after loading a seller assessment so the current gate value is visible. Every policy/gate mutation requires reason and evidence.
- Configured due days apply to newly issued commercial statements. Grace days are used to evaluate overdue postpaid invoices. Existing invoices are not rewritten.
- Buyer payments remain seller-direct. PREPAID credit is seller money separately transferred and verified for payment to KuraliUpdates; it is not buyer money, escrow or an automatic bank debit.

### Seller overview and order filters

The Overview shortcuts use Needs acceptance (PLACED), Preparing (ACCEPTED_BY_SELLER) and Ready for pickup (READY_FOR_PICKUP). Each replaces the previous search and status. All orders clears both. The five-row action queue shows placed orders before those in preparation. Review opens Orders with the order ID as the existing text search, which can also match similar IDs. It never advances an order. Inventory shortcuts retain their existing destinations.

Orders announces the filtered count in a status region. Clear filters resets both fields and focuses search. With filters applied, only matching order sections appear. The no-match message uses the total filtered list, including completed and cancelled orders. The separate adjustments and refund workspace remains independent of order filtering.

Local synthetic Chromium checks in e2e/local/seller-queue.spec.ts cover 320, 390 and 1280 CSS pixels, keyboard, reduced motion, touch and filter reset. At 320px the first Review target moved from y=516 to 422.5 and grew from 32.5 to 44 CSS pixels high. Measurements exclude the surrounding portal shell. Staging and physical-device validation remain pending.

### Inventory availability and recovery

The low-stock and out-of-stock counts in Home and Inventory open the full matching subset, clearing an earlier search. The stock selector still supports combining a stock level with a search. Clear filters returns focus to search.

A successful empty product list is distinct from a failed request or an invalid list. If the inventory read fails, the portal hides unverified stock and counts, blocks product changes and offers Retry inventory. After a product-only failure, retry reads only the product list. When the profile request fails or the seller identity cannot be confirmed, retry requires a full profile refresh. A stale approval cannot enable stock writes. A pending or null status leaves the draft intact and publishing disabled. After an uncertain write, check the refreshed catalogue before repeating the action. Retry never sends a second mutation. Existing approval, stock thresholds, field validation and seller API routes remain in effect.

Local Playwright coverage in `e2e/local/seller-inventory.spec.ts` uses synthetic seller context and intercepted responses. It covers 320, 390 and 1280 CSS pixels, keyboard controls, reduced motion, recovery from unavailable or malformed inventory, pending approval, uncertain deletion and confirmed stock editing. It does not verify real account permissions, persistent writes or physical devices.


The portal serializes inventory refresh, save and removal within the mounted workspace. This prevents same-turn duplicate submissions, without providing cross-tab or server idempotency. A malformed save response triggers the same read-back as an uncertain write.

`SellerProductRequest` allows nullable, non-negative integer stock. `SellerService` defaults omitted or null input to zero and the existing seller mapper displays an explicit null response as zero. Negative or fractional stock, nonpositive MRP or seller price, seller price above MRP, and negative effective prices cannot verify inventory. A zero effective price is allowed. The synthetic browser suite includes rejected, HTTP-error and malformed profile responses, pending approval, retained drafts and duplicate-submit checks.

### Purchase bills and seller sessions

Purchase bills, commercial terms, commission ledger and subscription invoices use the portal’s same-origin fetch wrapper. No local bearer token is required. The browser sends the HttpOnly session cookie and the client attaches the CSRF header for writes. Leave multipart boundaries to the browser. The server resolves the active seller from the authenticated session, never from a seller ID supplied by the workspace.

Upload and item review do not post inventory. Confirm or skip pending lines and explicitly submit confirmed items. After an uncertain result check the bill and inventory before retrying. The client does not replay writes. Local intercepted Chromium tests cover missing local tokens, CSRF bootstrap, multipart upload and denied or uncertain writes. Real cookie issuance, proxy forwarding, OCR and database effects still require isolated authenticated verification.
