# KuraliUpdates system architecture

## System shape

KuraliUpdates is a web marketplace with five role experiences (Buyer, Seller, Delivery, Daily Help Professional and Admin) sharing one React application/runtime and one Spring Boot modular-monolith backend. It is not a set of independently deployed backend microservices and does not use Module Federation.

```mermaid
flowchart TB
  U[Browser: Buyer / Seller / Delivery / Daily Help / Admin]
  V[Vercel: React + TypeScript + Vite static web apps]
  P[Vercel same-origin rewrite: /api/v1/*]
  R[Render: Dockerized Spring Boot REST service]
  S[Security: session / roles / ownership / CSRF]
  D[Domain services and transactions]
  O[(Oracle Autonomous Database)]
  F[Flyway schema migrations]
  U --> V --> P --> R --> S --> D --> O
  R --> F --> O
  D --> O
  E[External integrations] <--> D
```

## Hosting and request path

- **Vercel** serves the React/Vite web application builds. The repository's `vercel.json` rewrites browser requests at `/api/v1/*` to the Render API. Browser code therefore uses a same-origin API path.
- **Render** runs the Dockerized Spring Boot service. The application binds to `0.0.0.0:$PORT`; its servlet context path is `/api/v1`.
- **Oracle** is the system of record. Spring datasource configuration uses the OCI TLS-authentication JDBC Thin connection string from `ORACLE_JDBC_URL`, with username/password in Render secrets. Hibernate schema generation is disabled; Flyway owns schema changes.
- The owner-designated hosted environment is shared staging. Do not infer a separate production environment from a hosting-provider label or public domain.

## Application boundaries

| Layer | Responsibility |
|---|---|
| React portals | Screens, navigation, forms, local interaction state and API calls |
| Vercel | Static asset delivery, SPA fallback, same-origin API rewrite and edge response headers |
| Spring controllers | HTTP contract, input validation and authentication boundary |
| Spring services | Use cases, role/ownership checks, state transitions and transaction boundaries |
| Repositories / JDBC | Oracle persistence and queries |
| Oracle / Flyway | Durable business state, constraints, indexes and schema evolution |

The backend is a modular monolith. Domain modules include identity/session, buyer/catalogue/cart, seller onboarding and operations, orders/negotiation, seller-direct payment and refunds, delivery/tracking, Daily Help, financial snapshots/billing, admin/privacy/compliance and diagnostics.

## External integrations

| Integration | Purpose | Configuration / behavior |
|---|---|---|
| Resend | Email sign-in/registration OTP and delivery handover OTP | Render: `RESEND_API_KEY`, `OTP_EMAIL_FROM`; email delivery fails when missing/rejected |
| MSG91 | SMS OTP | Render: `MSG91_AUTH_KEY`, `MSG91_TEMPLATE_ID`, optional `MSG91_COUNTRY_CODE` (default 91) |
| Google Cloud Vision | Optional seller purchase-invoice OCR | Render: `APP_SELLER_INVOICE_VISION_API_KEY` or `SELLER_INVOICE_VISION_API_KEY`; without it, OCR is unavailable and seller manual review is used |
| ClamAV (`clamd`) | Malware scan for seller-uploaded private documents and purchase invoices | Render backend: `CLAMAV_HOST`, `CLAMAV_PORT`, `CLAMAV_TIMEOUT_MS`; missing/unavailable/indeterminate scanner fails closed |
| Maps | Map display/routing | OpenStreetMap fallback; Google Routes-dependent road routing requires valid backend credentials/configuration |
| Seller email notices | Commercial statement notice status | An outbox/status record is not proof of email delivery; do not represent PENDING as delivered |

## Authentication and data protection

Browser sessions use Secure, HttpOnly, host-only cookies and double-submit CSRF protection. The backend resolves role and record ownership from the authenticated session; client-supplied seller, buyer, agent or professional IDs are not authorization. OTP values are short-lived, stored as hashes and subject to attempt/rate/cooldown controls. Never log OTPs, cookies, CSRF values, provider keys or private documents.

## Runtime readiness

- `/api/v1/health/live`: process liveness.
- `/api/v1/health/ready` and `/api/v1/health`: database/migration readiness; not ready while Flyway or Oracle connectivity is unavailable.
- Vercel deployment readiness and Render deployment readiness are separate. A static frontend being READY does not prove API or Oracle readiness.

## Current business invariants

- Grocery buyer funds are paid directly to the seller. KU does not collect, escrow, net or auto-debit product payments.
- Product GST is seller-side; KU commission and GST on KU commission are distinct. Tax/fee activation remains subject to approved configuration and CA/legal sign-off.
- Seller invoice OCR is assistive only. Seller must review and confirm each product line before catalogue/inventory changes.
- Delivery and Daily Help OTPs authorize specific lifecycle transitions; OTPs must never be treated as generic login credentials.
- Financial order snapshots are immutable; corrections use linked adjustment/reversal/credit records.
- Private seller documents are accessible only through authorized backend flows and must pass malware scanning before review/download.

## Canonical references

- [End-to-end architecture and flows](docs/ALL-FLOWS-END-TO-END.md)
- [Buyer and Daily Help](docs/BUYER-AND-DAILY-HELP.md)
- [Seller operations](docs/SELLER-OPERATIONS.md)
- [Financial and order commerce](docs/FINANCIAL-AND-ORDER-COMMERCE.md)
- [API reference](docs/API.md) · [Database reference](docs/DATABASE.md)
- [Security and compliance](docs/SECURITY-AND-COMPLIANCE.md) · [Deployment](DEPLOYMENT.md)
