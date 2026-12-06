# KuraliUpdates — current end-to-end architecture and functional flows

This document describes the current source-backed product and integration flows. It is a functional reference, not a change log. If a behavior is controlled by a provider key, feature flag or admin setting, that dependency is stated explicitly.

## 1. Deployment and runtime architecture

```mermaid
flowchart TB
  subgraph Browser
    B[Buyer]
    S[Seller]
    D[Delivery partner]
    H[Daily Help professional]
    A[Admin]
  end
  subgraph Vercel
    WEB[React 19 / TypeScript / Vite web builds]
    RW[Same-origin rewrite /api/v1/*]
    SPA[SPA fallback /index.html]
    WEB --> RW
    WEB --> SPA
  end
  subgraph Render
    API[Spring Boot REST API in Docker]
    AUTH[Session, CSRF, role and ownership security]
    MOD[Domain services and transactions]
    FLY[Flyway migrations]
    API --> AUTH --> MOD
    API --> FLY
  end
  DB[(Oracle Autonomous Database)]
  B --> WEB
  S --> WEB
  D --> WEB
  H --> WEB
  A --> WEB
  RW --> API
  MOD --> DB
  FLY --> DB
  subgraph External services
    RESEND[Resend email API]
    MSG91[MSG91 SMS API]
    VISION[Google Cloud Vision - optional]
    CLAM[ClamAV clamd]
    MAPS[OpenStreetMap / configured Google Routes]
  end
  MOD <--> RESEND
  MOD <--> MSG91
  MOD <--> VISION
  MOD <--> CLAM
  WEB <--> MAPS
  MOD <--> MAPS
```

**Hosting facts:** Vercel serves the web app and rewrites `/api/v1/*` to the Render backend. Render runs the Spring Boot Docker service. The API context path is `/api/v1`; Oracle is the durable store and Flyway owns schema evolution. The owner-designated hosted environment is shared staging. This repository does not prove a separate production environment.

## 2. Role portals and current capabilities

| Portal | Current functional areas |
|---|---|
| Buyer | Registration/sign-in, profile and addresses, product discovery/search, seller comparison, cart/checkout, bargaining, orders, delivery tracking, issue reporting, returns/refunds status, Daily Help discovery and booking |
| Seller | Registration/application, business profile, compliance documents, onboarding status, store/catalogue/stock/pricing, purchase-bill OCR/manual entry, orders/fulfilment, payment destination and payment decisions, complaints/issues, returns, financial summaries/statements |
| Delivery | Profile and availability, available jobs, claim/assignment, pickup/delivery status, buyer handover OTP, location/tracking, eligible return pickup/handover |
| Daily Help professional | Registration/profile, availability and slots, assigned bookings, start OTP, completion OTP or authorized override, earnings/dashboard |
| Admin | Seller lead CRM and application/document review, seller activation/configuration, complaint policy and seller suspension, order operations/refunds, seller payments/reconciliation/statements, reports, privacy/compliance settings, security/MFA and platform operations |

The server is authoritative for actor identity, ownership, prices, stock, assignment, state transitions and financial values. Hiding a control in the browser is not authorization.

## 3. Authentication and OTP

```mermaid
sequenceDiagram
  participant UI as Browser portal
  participant API as Spring Boot API
  participant OTP as OTP service
  participant DB as Oracle
  participant Mail as Resend
  participant SMS as MSG91
  UI->>API: Request OTP (identifier + channel)
  API->>OTP: Validate identity, channel policy, abuse limits
  OTP->>DB: Reserve resend cooldown / rate-limit bucket
  OTP->>OTP: Generate six-digit OTP; hash for persistence
  alt EMAIL channel
    OTP->>Mail: Send email via Resend
  else SMS channel
    OTP->>SMS: Send SMS via MSG91
  end
  OTP->>DB: Persist OTP hash, expiry and attempt state
  API-->>UI: Dispatch accepted or provider/configuration error
  UI->>API: Verify identifier + channel + six-digit code
  API->>DB: Verify hash, expiry and attempt count; consume once
  API-->>UI: Establish authenticated session
  UI->>API: Bootstrap current user and authorized roles
```

Current source behavior:
- Email OTP uses Resend `https://api.resend.com/emails`; required Render settings are `RESEND_API_KEY` and `OTP_EMAIL_FROM`.
- SMS OTP uses MSG91; required settings are `MSG91_AUTH_KEY` and `MSG91_TEMPLATE_ID`; country code defaults to 91.
- OTP is six digits, expires after ten minutes, is persisted as a hash and is limited to five verification attempts. Resend cooldown is read from `DELIVERY_CONFIGURATION` (default/fallback 20 seconds, bounded 5–300); rate limits also apply.
- Actual channel requirements depend on the admin-configured registration OTP policy and the flow. Do not assume both email and SMS are always mandatory.
- If provider configuration is missing or provider dispatch fails, the request fails; do not claim that a code was delivered.
- Browser sessions use Secure, HttpOnly, host-only cookies and double-submit CSRF. Session and role ownership are enforced by the backend.

## 4. Seller onboarding and document review

```mermaid
flowchart TD
  START[Seller starts registration] --> OTP[Verify configured contact OTPs]
  OTP --> DRAFT[Save registration draft and business details]
  DRAFT --> DOC[Upload applicable business/compliance documents]
  DOC --> SCAN[ClamAV malware scan]
  SCAN -->|Clean| REVIEW[Admin CRM review]
  SCAN -->|Infected / unavailable / indeterminate| HOLD[Reject or quarantine; fail closed]
  REVIEW -->|Needs information| FOLLOW[Lead note / follow-up / resubmission]
  FOLLOW --> REVIEW
  REVIEW -->|Approved and activated by admin| ACTIVE[Seller can operate store]
```

Seller registration collects business identity, address/locality, contact details, operating hours, agreement acceptance and applicable compliance data. The admin CRM tracks leads/applications, notes, follow-ups and review state. Seller activation is a manual admin decision; successful OTP or document upload alone does not activate a seller. Private seller documents are seller-scoped and admin review/download is permission-gated. Malware scanning is a prerequisite; a missing or unavailable ClamAV service fails closed.

## 5. Seller purchase invoice OCR and catalogue entry

```mermaid
sequenceDiagram
  participant Seller as Seller portal
  participant API as Spring Boot
  participant Scan as ClamAV
  participant DB as Oracle
  participant OCR as SellerInvoiceOcrService
  participant Vision as Google Cloud Vision
  Seller->>API: Upload JPG / PNG / PDF
  API->>API: Check allow-list, signature, size (5 MB), seller scope and duplicate hash
  API->>Scan: Scan upload using clamd INSTREAM
  alt Clean scan
    Scan-->>API: CLEAN
    API->>DB: Store seller-owned invoice BLOB and invoice metadata
    API->>OCR: Extract invoice text
    alt PDF contains embedded text
      OCR->>OCR: Extract locally with PDFBox
    else Image or scanned PDF and Vision key configured
      OCR->>Vision: DOCUMENT_TEXT_DETECTION (PDF max 10 rendered pages)
      Vision-->>OCR: OCR text
    else OCR key missing / provider failure
      OCR-->>API: No OCR text; manual review path
    end
    API-->>Seller: Candidate lines / manual entry
    Seller->>API: Review, skip/add lines, confirm quantity, MRP and selling price
    API->>DB: Create/update catalogue only after seller confirmation
  else Infected / scanner unavailable / indeterminate
    Scan-->>API: Reject / error
    API-->>Seller: Upload not accepted for review
  end
```

Rules:
- ClamAV scanning is required for accepted document processing and fails closed on missing configuration, timeout or indeterminate response.
- Google Cloud Vision is optional. It is configured only on the backend through `APP_SELLER_INVOICE_VISION_API_KEY` (legacy alias `SELLER_INVOICE_VISION_API_KEY`).
- PDF embedded text is extracted locally first. Scanned PDFs render at most ten pages for Vision OCR.
- OCR output is heuristic and untrusted. It does not publish products or stock automatically. Seller must confirm product identity, quantity, MRP and selling price.
- OCR provider acceptance, billing and data-processing settings must be checked separately from source implementation.

## 6. Online Shop checkout, payment and refund

```mermaid
sequenceDiagram
  participant Buyer
  participant API as Spring Boot
  participant DB as Oracle
  participant Seller
  participant Rider as Delivery partner
  Buyer->>API: Browse / cart / checkout
  API->>DB: Validate seller, product, price, stock, offer and delivery rules
  API->>DB: Create seller-owned order(s) and checkout group
  API-->>Buyer: Order confirmation and seller payment instructions
  alt UPI / direct transfer
    Buyer->>Seller: Pay seller directly using configured payment instructions
    Seller->>API: Record payment decision/evidence
    API->>DB: Update payment state and financial records
  else Cash on delivery
    Note over Buyer,Seller: Payment is made directly to the seller at the supported handover point
    Buyer->>Seller: Pay seller directly on delivery / pickup
    Seller->>API: Record payment decision/evidence
    API->>DB: Update payment state and financial records
  end
  Seller->>API: Accept / prepare / update order
  alt Delivery
    Rider->>API: Claim eligible job
    API->>DB: Assign rider and persist lifecycle state
    Rider->>API: Pickup and delivery status
    API->>Buyer: Show server-backed tracking/status
    Buyer->>Rider: Share handover OTP at physical delivery
    Rider->>API: Submit OTP for assigned order
    API->>DB: Verify OTP and complete delivery transition
  else Store pickup
    Seller->>API: Mark ready / hand over under supported flow
  end
  opt Return / refund
    Buyer->>API: Raise eligible return or issue
    Seller->>API: Review, accept/decline, record received quantity and refund evidence
    API->>DB: Record return/refund and linked financial reversal/credit
    Seller->>Buyer: Refund directly outside KU payment rails
  end
```

- Checkout is server-authoritative for seller ownership, product price, stock, accepted bargain offer, delivery eligibility and order totals.
- Multi-seller checkout creates seller-owned suborders linked by a checkout group.
- Grocery buyer funds go directly to the seller. KU does not receive, pool, escrow, net or automatically split buyer product payments.
- Payment status and fulfilment/order status are separate state dimensions.
- Seller records external payment/refund decisions and references; platform records the evidence/status but does not independently settle the bank transfer.
- Buyer/seller financial summaries read immutable order-time snapshots. Corrections use linked adjustment, commission reversal, credit note or prepaid-ledger entries.
- Product GST is seller-side. KU commission and GST on commission are separate. Tax and fee rules remain inactive until configuration and CA/legal approvals are complete.

## 7. Delivery partner lifecycle

A delivery partner registers and is linked to an authenticated user. Admin approval/activation and availability control job access. Available-job responses omit buyer private contact/location data until assignment. Claiming a job binds it to the authenticated agent. Pickup/delivery transitions, OTP validation, tracking and payout snapshots are server-side. Delivery handover OTP is sent to the buyer email through Resend when that path is invoked; email provider configuration is required. Do not expose OTP in public order views or logs. Return pickup/handover is a separate authorized delivery workflow.

## 8. Daily Help lifecycle

```mermaid
stateDiagram-v2
  [*] --> BOOKED: Buyer books service + available slot
  BOOKED --> ASSIGNED: Professional assigned
  ASSIGNED --> IN_PROGRESS: Professional submits start OTP
  IN_PROGRESS --> COMPLETED: Valid completion OTP
  IN_PROGRESS --> COMPLETED: Authorized admin override with reason
  BOOKED --> CANCELLED: Authorized cancellation
  ASSIGNED --> CANCELLED: Authorized cancellation
  COMPLETED --> [*]
  CANCELLED --> [*]
```

Booking validates service, buyer details, schedule, requested duration and slot. Slot reservation and booking creation are transactional. Start OTP is required before work begins; completion OTP is required to complete, except for an authorized override with a recorded reason. Professionals manage profile, availability, slots and assigned jobs; earnings/dashboard are derived from backend records.

## 9. Seller operations, complaints and returns

Seller portal capabilities include catalogue/stock/pricing, store availability, active orders, payment destination, payment confirmation/refund decision, complaints/issues, return decisions/receipt, invoice OCR/manual entry and financial statements. Admin configures the unresolved complaint threshold; reaching the configured threshold suspends the seller from new orders until the required issues are resolved. The current seeded threshold is five, but admin configuration is authoritative.

Return lifecycle includes buyer eligibility/request, seller decision, physical return receipt/condition/quantity, eligible delivery-agent pickup/handover and seller-recorded external refund evidence. Seller funding/payment happens outside KU payment rails.

## 10. Admin operations

Admin workflows cover seller lead CRM and applications, document review, seller activation, seller business/payment configuration, complaint policy, order notes/events/refunds, returns, financial reconciliation and reports, statement generation/PDF/outbox status, privacy requests/notice acknowledgement, compliance configuration, security audit and MFA. Admin actions are role/permission/step-up protected and audited where configured. A PDF seller statement is a commercial statement, not a statutory GST invoice. An email outbox PENDING state is not delivery confirmation.

## 11. Main persistence domains

Oracle stores users/sessions/addresses, sellers/documents/applications, products, orders/items, seller payments/issues/returns, delivery agents, negotiation, Daily Help services/professionals/slots/bookings, financial snapshots/components, seller billing/ledger/credit notes, privacy/compliance and security audit records. JPA entities and Flyway migrations are documented in [DATABASE.md]; endpoint contracts and role boundaries are in [API.md].

## 12. Provider and operational configuration matrix

| Setting | Hosting location | Required/optional | Failure behavior |
|---|---|---|---|
| `ORACLE_JDBC_URL`, `ORACLE_USERNAME`, `ORACLE_PASSWORD` | Render secrets | Required | API remains unready when DB/migrations unavailable |
| `RESEND_API_KEY`, `OTP_EMAIL_FROM` | Render secrets | Required for email OTP/delivery OTP | Dispatch fails; no delivery claim |
| `MSG91_AUTH_KEY`, `MSG91_TEMPLATE_ID` | Render secrets | Required for SMS OTP | Dispatch fails |
| `APP_SELLER_INVOICE_VISION_API_KEY` | Render secrets | Optional OCR | Manual invoice review if absent |
| `CLAMAV_HOST` etc. | Render environment/network | Required for scanned uploads | Fail closed |
| Google Routes credentials | Backend secret/config | Optional advanced road routing | OSM fallback; no road-optimized route claim |

## 13. Health, tests and deployment boundary

- Liveness: `/api/v1/health/live`.
- Readiness: `/api/v1/health/ready` and `/api/v1/health`.
- Vercel deployment, Render deployment, Oracle migration state and provider configuration are separate checks.
- Unit/CI tests do not prove live provider delivery, Oracle-backed transaction correctness, email receipt, OCR accuracy, malware scanner availability or legal approval.
- Follow [Deployment](../DEPLOYMENT.md), [Testing and release](TESTING-AND-RELEASE.md), [Security](SECURITY-AND-COMPLIANCE.md), [API](API.md) and [Database](DATABASE.md).


---

## 14. Source-level transaction flows and ownership boundaries (6 December 2026)

This section records the executable path from UI action through frontend API, controller, service, persistence and response. The route list is an implementation index; DTO fields and branch conditions remain defined by the referenced Java DTO/controller/service source. A route existing does not imply every actor may call it.

### 14.1 Buyer identity, profile and address

1. The portal calls `authApi` for registration checks, OTP dispatch, OTP verification, role discovery, onboarding status, current profile, address CRUD, refresh and logout.
2. `POST /auth/send-otp` validates the identifier/channel/mode and abuse policy, applies the persisted resend/rate-limit controls and dispatches through the configured provider.
3. `POST /auth/verify-otp` validates and consumes the OTP; successful verification creates/rotates the authenticated session. Role/profile linkage is resolved server-side. The browser's selected role is not proof of role ownership.
4. `GET /auth/me/roles` and `GET /auth/onboarding-status` determine which role experiences the account may enter.
5. Profile and saved-address changes use `GET/PUT /auth/me` and `GET/POST/PUT /auth/me/addresses`; default-address selection is a separate `PUT /auth/me/addresses/{addressId}/default`.
6. Address ownership and one-default-address constraints are backend/database responsibilities. Client-side address IDs are references, not authorization.

### 14.2 Catalogue, comparison, bargaining and checkout

1. Catalogue/search clients load product and seller data. The browser may filter or compare offers but cannot authoritatively set stock, seller ownership, current price, negotiated price, delivery distance, fee rules or final payable.
2. Negotiation uses `/negotiations`: create/list conversations, read notifications, mark a notification read, add messages and respond to offers. Checkout accepts an offer only when the backend recognizes the accepted offer and validates its ownership/status/price.
3. Single-seller checkout posts to `POST /buyers/orders`; multi-seller checkout posts to `POST /buyers/orders/checkout`. The frontend selects the route from the distinct seller IDs in the cart.
4. The checkout payload contains product IDs, quantities and optional negotiated/accepted-offer references. Multi-seller checkout additionally carries the buyer delivery address/locality, fulfilment mode and available delivery coordinates/place ID. The server derives commercial values from persisted catalogue/configuration state.
5. The frontend sends `Idempotency-Key` and `X-Correlation-ID`. It persists the idempotency key for the same serialized request in session storage and retains the cart if the network outcome is ambiguous or the response lacks a confirmed order ID. On a retry, the UI must check order history before assuming that the first request failed.
6. A multi-seller checkout creates separate seller-owned order records linked to a checkout group. The checkout group is a buyer-facing/dispatch grouping construct; it does not collapse seller order ownership, payment status, seller fulfilment or financial ledgers into one commercial order.
7. Buyer order history is loaded from `GET /buyers/me/orders` and grouped for presentation. Cancellation uses `POST /buyers/orders/{orderId}/cancel`; assigned-order cancellation is not equivalent to a supported rider reassignment workflow.
8. The backend persists order-time financial snapshots when the applicable order path creates them. Historical orders without snapshots remain explicitly legacy; current configuration must not be used to silently reconstruct historical amounts.

### 14.3 Seller-direct payment and refunds

1. Buyer payment options are read from `GET /buyers/orders/sellers/{sellerId}/payment-options`; order and checkout-group payment views use `GET /buyers/orders/{orderId}/payment` and `GET /buyers/orders/checkout-groups/{checkoutGroupId}/payments`.
2. Buyer submits a payment reference/UTR through `POST /buyers/orders/{orderId}/payment/utr`. A reference is evidence submitted by the buyer, not independent bank settlement confirmation.
3. Seller configures the seller-owned payment destination through `GET/PUT /sellers/me/payment-destination` and acts on payment records through `POST /sellers/me/payments/{paymentId}/decision`.
4. Buyer refund requests and order issues use the buyer payment controller. Seller refund actions and seller order-adjustment actions record operational decisions/evidence; they do not make KU the holder or processor of buyer product funds.
5. Admin payment-destination and order operations provide review/exception handling. The system must keep requested, seller-confirmed, admin-reviewed and externally settled states distinct; source-recorded evidence is not proof that a bank transfer actually settled.
6. Item unavailability and partial refund flows use order-adjustment batches and a separate refund destination capture. Original order/payment facts remain auditable; adjustments and reversals are additional records.

### 14.4 Forward delivery and persisted routes

1. The delivery portal loads the authenticated agent profile and availability, then requests dispatchable jobs from `GET /delivery/jobs/available`.
2. A multi-seller checkout is dispatchable as one buyer delivery unit only when all required child seller orders satisfy the route/job readiness predicate. An independent buyer order remains a separate job even if it is assigned to the same rider route.
3. A rider can claim one order with `POST /delivery/jobs/{orderId}/claim` or a complete checkout group with `POST /delivery/jobs/checkout/{checkoutGroupId}/claim`. The service serializes rider mutations by locking the rider row before locking the target order/group rows. Preserve this lock order in every new operation that mutates rider assignment/state.
4. Route headers, order membership and ordered stops are persisted in `DELIVERY_ROUTES`, `DELIVERY_ROUTE_ORDERS` and `DELIVERY_ROUTE_STOPS`. These tables are dispatch projections; `ORDERS` remains authoritative for each buyer/seller order state and commercial facts.
5. Capacity, road-route/detour and ETA-gap checks are evaluated using the configured route rules and available route snapshot. The route is not merely a browser-generated list. Google Routes is used only when configured; the documented fallback/provider behavior must be read from `GoogleRoutesService` and the active configuration.
6. The rider confirms seller pickup with `POST /delivery/jobs/{orderId}/confirm-pickup`. Delivery OTP resend uses `POST /delivery/jobs/{orderId}/resend-otp`; verification/completion uses `POST /delivery/jobs/{orderId}/verify-otp`. OTP is for the relevant buyer handover and is not exposed in ordinary order views.
7. Independent orders on the same route complete independently. A combined multi-seller checkout preserves the checkout-level handover contract. A route is closed only when no active forward-delivery orders remain; stop identity is keyed by route, stop type and order identity.
8. The browser refreshes backend order, rider and route state after successful verification. It must not estimate payout or optimistically mutate authoritative earnings.
9. Store-pickup/collection orders and seller return pickups are not ordinary forward-delivery stops. Return pickup remains a separate lifecycle and is not counted as forward-route capacity.

### 14.5 Seller return lifecycle

1. Buyer checks `GET /buyers/orders/{orderId}/return-eligibility` and creates a return through `POST /buyers/orders/{orderId}/returns`; buyer return history is `GET /buyers/me/returns`.
2. Seller views `GET /sellers/me/returns` and records a decision, received quantity/condition and refund evidence using the seller return endpoints.
3. If agent pickup is required, the return appears in the separate delivery-return queue. Agent claims, records pickup and hands the item to the seller through the delivery-return endpoints.
4. Return cases/events are stored separately from forward delivery routes. Return pickup must not silently join or mutate a forward route's stop list.
5. Eligibility depends on order/item state, product/category return policy, configured return window and non-returnable overrides. A UI-visible return button is not an eligibility grant.

### 14.6 Daily Help booking and service execution

1. Buyer loads the service catalogue and availability. Availability is a view of eligible windows, not a reservation hold.
2. Buyer submits service, buyer/address snapshot, locality, scheduled start, requested duration and slot identity to `POST /daily-help/bookings`. The service revalidates the current service/provider/slot rules and conflict constraints transactionally.
3. The professional uses profile/availability/slot operations and the available-jobs/accept endpoints. The buyer reads booking list/latest/detail and can cancel only where current booking state allows.
4. Professional starts the booking using the start-OTP operation. The start code is checked against the booking and consumed according to the service's attempt/expiry policy; booking state changes only after server validation.
5. Completion uses the completion OTP path or the explicit authorized override path. Override is an admin-controlled exception, not a general client bypass.
6. Professional earnings are read from the backend projection. A frontend estimate or booking card does not create a payout/settlement.
7. Admin manages service catalogue, professional verification/availability and Daily Help turnaround configuration. The system does not prove independent worker classification, insurance or legal compliance.

### 14.7 Seller onboarding, compliance documents and purchase invoices

1. Seller lead capture/contact verification is separate from seller application creation/continuation. Lead capture and application-token operations must not be conflated with an authenticated seller profile.
2. A seller can save/resume/delete a registration draft at `/sellers/me/draft`; application submission and review have separate endpoints and state.
3. Seller document upload uses multipart form data at `POST /sellers/me/documents`. The service validates seller ownership, allowed type/size/content signature, stores the private document and invokes the configured malware scan. Missing/indeterminate scanner configuration fails closed.
4. Admin lists/downloads/scans/verifies seller documents through admin-scoped document endpoints. Upload or OTP success alone does not activate a seller.
5. Purchase invoice upload uses the seller business controller. OCR can extract candidate lines (PDF text extraction and optional Vision for scanned content/images); candidates are untrusted and require seller review. Seller-confirmed items are posted to inventory only through the explicit inventory-posting action.
6. OCR being configured or a candidate being extracted does not establish accuracy, supplier authenticity, tax credit eligibility or statutory compliance.

### 14.8 Seller complaints, service-level handling and suspension

1. Buyer order issue creation is separate from seller complaint response and admin policy configuration.
2. Seller reads own complaints and responds; the service records the response against the issue/order ownership boundary.
3. Admin reads/updates complaint suspension threshold and policy history. Threshold changes are audited.
4. Complaint suspension/reminder processing is source-backed only to the extent the corresponding service/scheduler/outbox code and configuration are active. A persisted reminder/outbox row is not proof that a notification provider delivered it.
5. Seller suspension is a controlled state transition; it must not be represented as a buyer refund or automatic order cancellation.

### 14.9 Seller commercial terms, billing and reconciliation

1. Admin creates effective-dated seller commercial terms (COMMISSION, SUBSCRIPTION or HYBRID). Terms are not a single mutable seller-level field.
2. At order creation, the applicable commercial term and seller platform fee rule are copied into the order financial snapshot when that order path supports snapshots.
3. Paid-order commission accrual uses the order snapshot first; only legacy orders without a snapshot use the legacy effective-term fallback. Platform fee accrual follows the same snapshot-first rule.
4. Commission, commission reversal, subscription charge, platform-fee charge, top-up credit, debit/credit note and prepaid allocation are distinct ledger/charge events. Refund reversal is a new negative ledger entry; it does not rewrite the original commission.
5. Seller billing preview is read-only. Invoice/statement issuance is idempotent for its seller/period/source set; prepaid credit allocation is serialized by seller and allocated oldest due first.
6. Current seller billing PDF documents are commercial statements. Their tax status is NOT_ASSESSED; current source does not implement statutory GST invoice calculation/issuance or confirm email delivery. Notice/outbox PENDING is not delivery.
7. Admin financial configuration writes DRAFT records with reason/evidence/actor attribution. Approval/rejection is separately audited; approval does not itself activate a rule. TIERED buyer platform fee and SELLER_SUPPLIED delivery classification are not supported by the current persisted contract.
8. Admin reconciliation is diagnostic/read-oriented: it reports mismatches and missing/unconfigured source facts; it does not silently backfill or correct historical orders.

### 14.10 Admin, privacy and security operations

- Admin seller review, account status/session revocation, order edits/cancellation/refund processing, COD configuration, seller activation and document review are separate audited operations.
- Admin MFA has status/enrollment/confirmation/verification operations. Sensitive action step-up/permission behavior is endpoint-specific; consult controller/security code rather than assuming all admin APIs have the same requirement.
- Privacy notice metadata/acknowledgement and privacy request creation/listing are not the same as request fulfilment. An admin status update does not prove export, correction, erasure or withdrawal has been completed.
- E2E auth/fixture/OTP/cleanup endpoints are test infrastructure. They are guarded by staging/shared-run controls and must never be exposed as ordinary product capabilities.
- Health live/readiness endpoints are operational probes, not a synthetic user journey or proof of every dependency's health.

## 15. Runtime, provider and evidence boundaries

| Capability | Source/configuration boundary | What source alone cannot prove |
|---|---|---|
| Email OTP | Resend credentials and sender configuration | Inbox delivery, spam placement, provider account status |
| SMS OTP | MSG91 credentials/template/country handling | Carrier delivery, template approval, sender registration |
| Seller document malware scan | ClamAV endpoint/configuration; fail-closed behavior | Scanner availability/version/signature freshness in a running environment |
| Invoice OCR | Local PDF text extraction; optional Google Vision | OCR accuracy, supplier legitimacy, GST eligibility |
| Maps/road routes | OSM client fallback and optional configured Google Routes | Google billing/quotas, road accuracy, live route latency |
| Oracle | JDBC/TLS and Flyway source | Applied migration history, live constraints/data, backup/restore |
| Vercel/Render | deployment/config files | Actual deployed SHA, health, provider environment, data region |
| Seller billing notifications | persisted notice/outbox records | Successful dispatch/delivery without an active worker/provider |
| Financial rules | draft/approval/activation records | CA/legal approval or actual tax treatment |

## 16. Source traceability and completeness contract

For a code-level change, trace and update all applicable layers, not just the UI label:

1. Portal route/entry point and role guard.
2. Component/workspace and its loading/empty/error/success states.
3. Frontend API module, exact HTTP verb/path, headers, query/body and response mapping.
4. Controller mapping, request DTO, validation and response type.
5. Service method, transaction boundary, authorization/ownership checks and state transition.
6. Repository/JPA/JDBC/native SQL and relevant locking/idempotency behavior.
7. Flyway migration(s), constraints, indexes, triggers and seed/configuration rows.
8. Provider/configuration dependency and fail-open/fail-closed behavior.
9. Unit/integration/E2E tests and exact commit SHA.
10. Operational evidence required to claim the behavior is live.

Unknown branches, legacy fallback, unsupported provider behavior and runtime-only evidence must be explicitly marked. Do not claim a flow is fully end-to-end merely because each layer has a similarly named class.


---

## 17. Validation and UI/backend parity

All form validation is documented in the dedicated [Validation Reference](VALIDATION-REFERENCE.md). The backend remains authoritative: browser `required`/numeric/file-picker constraints and frontend domain validators are usability controls only. Key server rechecks include registration identity/OTP and role rules, seller service-area/compliance checks, product price/discount/stock checks, server-priced checkout with inventory/offer/radius/route checks, Daily Help slot/time/conflict checks, delivery ownership/state/OTP checks, document MIME/signature/size/malware checks, return eligibility/proof constraints, financial effective-date/rate checks and privacy request allowlists.

Known mismatches are intentionally called out rather than hidden: 60-second UI OTP countdown vs configurable server cooldown; saved-address coordinate persistence vs UI/checkout coordinate validation; product numeric/text validation coverage; delivery return proof format and return reason length; purchase-invoice file-size/review checks; and the absence of a complete matching financial-config UI validator inventory. See the validation reference before changing any form or API contract.
