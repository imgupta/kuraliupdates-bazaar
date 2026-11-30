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
