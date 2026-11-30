# API contract index

Base path: `/api/v1`. Backend controllers and DTOs are authoritative; update this index when public contracts or authorization rules change.

## Conventions
- JSON for ordinary requests/responses; multipart form-data for seller document uploads.
- Authenticated browser endpoints use the configured session-cookie mechanism with CSRF protection; non-browser clients must follow the supported authentication contract. Do not assume a bearer token is accepted unless the endpoint/client contract explicitly says so.
- Validate input at the boundary and enforce role/record ownership in services.
- Return DTOs, never persistence entities.
- Errors must not expose stack traces, SQL, secrets or private document content.

## Domain areas
| Domain | Responsibilities |
|---|---|
| Authentication | OTP registration/verification, sign-in, current identity |
| Buyer | Profile, saved addresses, catalogue, cart and checkout |
| Seller | Profile, products, orders, onboarding documents and compliance status |
| Admin | Seller review/approval, document verification and operational configuration |
| Orders | Checkout groups, seller suborders, order state and pickup/delivery |
| Bargaining | Negotiation chat, accepted-offer validation and negotiated item price |
| Delivery | Agent profile, available jobs, claim, OTP, location and payout |
| Daily Help | Service catalogue, provider profile, slots, booking and job lifecycle |
| Tracking | Order/rider tracking and location reads |

## Full workflow reference

See [All flows end-to-end](ALL-FLOWS-END-TO-END.md) for role journeys, endpoint families, security/ownership boundaries, transaction rules, Oracle entity map, class diagram, sequence diagrams and E2E acceptance matrix. See [Daily Help end-to-end design](DAILY-HELP-END-TO-END.md) for the detailed Daily Help contract and lifecycle.

## Seller documents
Seller-owned upload/list operations are implemented under `/sellers/me/documents`; admin review/download/verification operations are role-restricted. Confirm exact controller mappings and DTOs in source before integrating. Never expose private file URLs.

## Contract change checklist
Update DTO validation, service/controller tests (including role and ownership boundaries), frontend domain client and contract tests. Update this index only for externally observable contract/security changes.

## Financial contract checkpoint — G1

See [Order Financial Contract](ORDER-FINANCIAL-CONTRACT.md) for component/charge vocabulary, party roles, approval lifecycle, rounding and all twelve open CA/business decisions. G1 adds Java DTO drafts only; no new route/controller/request binding or runtime API behavior is introduced. Existing PR2 buyer/seller snapshot read endpoints remain unchanged.


## PR3 admin seller financial reconciliation endpoints

All routes below require an authenticated `ROLE_ADMIN` session:

| Method | Route | Purpose |
|---|---|---|
| GET | `/admin/seller-financial-reconciliation/sellers?q=` | Search seller directory (maximum 50 results) |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/orders?from=&to=&page=&size=&orderStatus=&paymentStatus=` | Paginated seller order reconciliation (date range limited to six months; page size 1–100) |
| GET | `/admin/seller-financial-reconciliation/sellers/{sellerId}/orders/{orderId}` | Snapshot components and seller ledger source inspection |
| GET | `/admin/seller-billing/sellers/{sellerId}/invoices/preview?periodStart=` | Read-only preview for a closed seller billing month |
| POST | `/admin/seller-billing/sellers/{sellerId}/invoices?periodStart=` | Idempotently issue selected seller's commercial statement |
| GET | `/admin/seller-billing/invoices/{invoiceId}/pdf` | Protected commercial statement PDF |
| GET | `/admin/seller-billing/invoices/{invoiceId}/email-status` | Outbox status; PENDING is not delivery confirmation |

The PDF is a commercial billing statement, not a GST/tax invoice. Tax is reported as not assessed while configuration/CA approval is absent; it must not be interpreted as zero-rated or exempt. Invoice email events remain pending because no verified provider worker/configuration is present. Do not claim delivery until a provider confirms success.


## PR4 admin financial report

`GET /admin/seller-financial-reports/summary?from=YYYY-MM-DD&to=YYYY-MM-DD` requires `ROLE_ADMIN` and accepts a maximum twelve-month range. It returns snapshot-backed product GMV, commission accrual/reversals, seller platform fee charges, invoice billed/paid/credit-note/outstanding totals, verified seller prepaid receipts, invoice allocations/restorations and seller-reported refund totals as separate fields. Buyer platform fee and delivery recognition remain explicitly unresolved. The endpoint is read-only.


## PR4 invoice credit note request

`POST /admin/seller-billing/invoices/{invoiceId}/credit-notes` requires `ROLE_ADMIN` and a JSON body containing `amount`, `reason`, and a 16–100 character `idempotencyKey`. Repeating the same request with the same key returns the existing credit note and does not restore prepaid twice. A changed amount/reason with the same key is rejected. The response includes the amount of invoice-allocated prepaid restored and net invoice outstanding after issued credit notes.


## PR4 admin order refund commission basis

`POST /admin/orders/{orderId}/refunds` requires `amount`, `reason`, and `commissionRefundBasis`. The latter is the product-only refund basis excluding GST and delivery; send `0` explicitly for delivery/other-only refunds. The field is required on every new admin refund request. The server rejects missing/negative basis, basis greater than the refund amount, cumulative product refund basis greater than the order's captured commission basis, and further product refunds when an earlier historical admin refund has unknown basis. It uses the snapshot commission basis when present; only orders with no financial snapshot use the legacy subtotal-less-discounts fallback. It does not infer a basis when a snapshot exists but its commission basis is unconfigured. Admin refund requests are serialized on the order row and blocked when a seller return, seller adjustment refund, or legacy seller refund is already open/recorded. Seller return requests are likewise blocked when an admin or legacy seller refund exists. The basis is persisted with the refund request. The field is nullable for historical rows; NULL means not recorded/unknown, not zero. When the admin records the provider transaction reference and marks the refund processed, the system appends a commission reversal if commission was already accrued; if it was not yet accrued, the next commission accrual subtracts the processed product refund basis. Refund amount and commission basis are distinct. V68 adds the nullable column, non-negative check and lookup index; the migration is not applied automatically by this PR.



## Admin seller directory search used by billing forms

`GET /admin/seller-financial-reconciliation/sellers?q={term}` requires admin authorization. The controller trims and uppercases the search term, rejects terms longer than 100 characters, and searches `SELLER_ID`, `STORE_NAME`, `OWNER_NAME`, and `EMAIL` with a maximum of 50 results. An empty query returns the first 50 sellers ordered by store name and seller ID. Returned directory fields include `SELLER_ID`, `STORE_NAME`, `OWNER_NAME`, `EMAIL`, `GST_NUMBER`, and `STATUS`. The AdminSellerBilling UI uses these rows for seller selection and display; the selected seller ID is passed to the existing effective-dated fee save operation. This UI change adds no endpoint.

