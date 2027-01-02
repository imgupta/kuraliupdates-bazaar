# Current product and engineering state

**Source baseline:** `main` at `54f1759003ffefe81627e7da8193e73dbf3d4d7c` (6 December 2026).  
**Evidence rule:** This page summarizes source and merged implementation. It does not certify live provider configuration, Oracle schema state, deployment health, legal compliance or production readiness.

## Product and portals

KuraliUpdates provides two customer journeys:

- **Online Shop:** local product discovery, seller comparison, bargaining where enabled, seller-grouped checkout, seller-direct payment recording, order tracking, issues and returns.
- **Daily Help:** service discovery, professional availability, booking and start/completion lifecycle.

The web application provides Buyer, Seller, Delivery, Daily Help Professional and Admin role experiences. These are role portals within a shared React application/runtime, not five independently deployed backend services.

## Runtime architecture

- Frontend: React 19, TypeScript, Vite and Tailwind.
- Web hosting: Vercel static web builds, including role-specific portal builds.
- API: one Dockerized Java/Spring Boot modular monolith on Render.
- Persistence: Oracle Autonomous Database.
- Schema evolution: Flyway SQL and Java migrations; Hibernate DDL generation remains disabled.
- Browser request path: Vercel same-origin `/api/v1` rewrite to the Render API unless an explicitly configured API base URL is used.
- The owner-designated hosted environment is shared staging. Do not infer a separate production environment from a custom domain or provider label.

## Current functional areas

### Buyer
Product discovery and search, seller comparison, negotiation, cart and multi-seller checkout, order history/tracking, payment status/reference, issue reporting, returns and Daily Help booking. Buyer grouped-order presentation preserves seller suborders and keeps Store Pickup orders independent.

### Seller
Registration and onboarding, admin-reviewed applications/documents, store/catalogue/inventory, purchase-invoice OCR with seller confirmation, orders and fulfilment, buyer issues/complaints, returns, seller payment/refund evidence, commercial terms, billing and statements.

### Delivery
Agent profile/availability, available jobs, claim, seller pickup confirmation, buyer handover OTP, location/tracking and eligible return pickup. Delivery supports persisted rider routes with compatible independent buyer orders and seller pickup stops. Rider-level locking serializes claim/pickup/completion/OTP resend operations. Returns remain a separate workflow and are not forward-delivery route stops.

### Daily Help
Professional registration/profile, verification, availability/slots, job/booking status, start and completion OTP, authorized override and earnings/dashboard.

### Admin
Seller CRM/onboarding and document review, seller/delivery/professional operations, order and return administration, complaints/policies, financial reconciliation/reporting, commercial/tax configuration review, privacy/compliance and security diagnostics.

See [Portal-wise functional reference](PORTAL-FUNCTIONAL-REFERENCE.md) and [All flows end-to-end](ALL-FLOWS-END-TO-END.md) for detailed role journeys.

## Integrations and configuration dependencies

- Resend: email OTP and delivery handover email.
- MSG91: SMS OTP when configured.
- Google Cloud Vision: optional seller invoice OCR; manual review remains available.
- ClamAV: seller document/invoice malware scanning; scanner failure is fail-closed.
- Maps: OpenStreetMap fallback; Google Routes road-routing features require valid configuration.

Source presence does not prove provider credentials, network access, sender verification or successful delivery.

## Financial and payment boundaries

- Grocery product payments are buyer-to-seller direct; KU does not collect, escrow or settle product funds.
- Seller commission, platform charges, buyer fees, delivery classification and applicable tax components are represented separately in financial configuration/snapshots and seller billing records.
- Financial rules are draft/review/approval controlled; approval alone does not activate a rule.
- Historical order financial snapshots are immutable; corrections use linked adjustment/reversal/credit records.
- Seller billing documents are commercial statements where tax is NOT_ASSESSED; do not describe them as statutory GST invoices.
- Seller-recorded refund evidence does not independently prove external settlement.
- Outbox PENDING does not prove email delivery.

See [Financial and order commerce](FINANCIAL-AND-ORDER-COMMERCE.md).

## Engineering and schema cleanup status

The recent clean-start work has delivered the following source changes:

- PRs #490 and #491: configurable delivery route foundation, persisted route/order/stop projection, route compatibility checks and typed delivery route contract.
- PR #498: rider-row locking for OTP resend, repository-backed available-job projection, typed delivery order mapping and explicit delivery API errors; return pickup remains separate.
- PR #497: stable authenticated user ID is required for role-profile resolution; contact fallback is limited to unlinked legacy profiles.
- PRs #494–#496: frontend runtime consumers migrated to domain APIs, legacy API facade retired, and order DTO compatibility guarded.
- PR #499: schema-ownership audit guard checks migration/versioning and profile-specific Flyway/Hibernate settings; seller commercial terms and billing source-of-truth documentation reconciled.

These changes do not complete the full clean-start project. Remaining work includes migration-to-JPA/JDBC/native SQL reconciliation, Oracle object parity, role-profile linkage evidence, remaining catalogue/order compatibility consumers, and an isolated disposable-Oracle clean-schema rehearsal.

**Flyway remains the schema migration authority.** Do not remove Flyway, enable Hibernate create/update, reset shared staging, or delete compatibility/data paths without the documented evidence and separately approved isolated rehearsal. No live Oracle dictionary/data query or schema reset is evidenced by the current source baseline.

The cross-domain audit and its evidence limits are in [Workstream 0 audit](CLEAN-START-WORKSTREAM-0-AUDIT.md), [backend lifecycle/schema audit](CLEAN-START-BACKEND-LIFECYCLE-AND-SCHEMA-AUDIT.md), [frontend API dependency/DTO matrix](CLEAN-START-FRONTEND-DEPENDENCY-MATRIX.md), and [clean-start plan](CLEAN-START-SIMPLIFICATION-PLAN.md).

## Buyer/Seller UI implementation status

The six planned UI workstreams are merged: shared UI foundation (#476), multi-order correctness/OTP boundary (#477), Buyer discovery/checkout and account/order presentation (#480), and Seller workspace extraction/lazy loading/recovery (#485). Automated CI evidence is recorded in the relevant merged PRs. Manual authenticated role walkthroughs, responsive visual review and assistive-technology review remain release sign-off tasks; do not infer their completion from CI.

## Canonical references

- [Architecture](../ARCHITECTURE.md) · [Deployment](../DEPLOYMENT.md)
- [Portal-wise functional reference](PORTAL-FUNCTIONAL-REFERENCE.md) · [All flows](ALL-FLOWS-END-TO-END.md)
- [Buyer and Daily Help](BUYER-AND-DAILY-HELP.md) · [Seller operations](SELLER-OPERATIONS.md)
- [Financial and order commerce](FINANCIAL-AND-ORDER-COMMERCE.md) · [API](API.md) · [Database](DATABASE.md)
- [Security and compliance](SECURITY-AND-COMPLIANCE.md) · [Testing and release](TESTING-AND-RELEASE.md)
- [Workstream 0 audit](CLEAN-START-WORKSTREAM-0-AUDIT.md) · [Frontend API dependency matrix](CLEAN-START-FRONTEND-DEPENDENCY-MATRIX.md)

## Evidence limitations

This repository snapshot cannot establish the currently applied Oracle migration version, live database object parity, actual provider delivery, deployed runtime health, production data residency, complete dynamic/external SQL writers, or legal/tax approval. Record those only with current environment-specific evidence.


## Documentation/source reconciliation status — 6 December 2026

The canonical technical references are being reconciled against source baseline `54f1759003ffefe81627e7da8193e73dbf3d4d7c`. The repository tree at that baseline contains 40 production controller classes, 49 production DTO source files plus 2 DTO test files, 22 JPA entity source files, 59 Flyway migration source files and 18 domain API client modules (plus shared transport/configuration). These counts are file inventories, not proof of runtime behavior or schema application.

### Implemented source areas

- Identity/session: OTP login/registration, role discovery, profile/address management, session refresh/logout, portal handoff, rate limiting and admin MFA.
- Buyer commerce: product search, seller comparison, negotiation, single-seller order and multi-seller checkout, order history/cancellation, seller-direct payment references, buyer issues, item adjustments and return requests.
- Seller operations: registration lead/draft/application, document upload/scan/review, catalogue/inventory/discounts, purchase-invoice OCR/manual review, order fulfilment, unavailable-item adjustment/refund evidence, complaints, payment destination, returns, commercial terms and billing.
- Delivery: agent profile/availability, available and assigned jobs, single-order and checkout-group claim, persisted route header/order/stop records, pickup, handover OTP and tracking. Return pickup is a separate flow.
- Daily Help: service catalogue, availability/slots, booking, professional acceptance, start OTP, completion OTP/authorized override and earnings projection.
- Admin: account and seller operations, application CRM, document review, orders/refunds/notes, COD/payment review, complaint policy, financial configuration/reconciliation/reports, billing, privacy/compliance, MFA and diagnostics.
- E2E infrastructure: run-scoped auth, fixtures, OTP capture/readiness and cleanup endpoints. These are not product endpoints.

### Known limitations and explicit non-claims

- This is a source audit. No live Oracle dictionary, `flyway_schema_history`, production data, backup/restore or clean-schema Oracle rehearsal was queried or changed.
- No statement here proves that a third-party provider delivered an email/SMS, that ClamAV was reachable, OCR was accurate, a refund settled externally or an outbox notice was delivered.
- Current seller billing PDF is a commercial statement with tax NOT_ASSESSED, not a statutory GST tax invoice. Draft/approved financial configuration is not automatically active or CA/legal-approved.
- Grocery buyer product funds are seller-direct; KU is not represented as product-fund custodian or escrow.
- Shared staging is the owner-designated hosted environment. A separate production environment, India residency, production backup policy and live deployment SHA require provider/account evidence.
- Frontend route guards and UI visibility are not authorization. Controller, service and data ownership checks remain the security boundary.
- Compatibility mappers and legacy financial/identity fallbacks remain until all consumers and legacy records are proven safe to remove.

### ST-15 · P0 · Seller UPI submission identity · Candidate, release verification pending

- A second seller session could decide a replacement reference on the same payment ID. A synthetic delivered-order fixture reproduced an incorrect paid state and commission; no live incident has been established.
- Require the displayed submission revision and an explicit Boolean. Stale decisions must not change payment, order, audit or ledger state. Authorization, direct seller collection, rejection reason, expiry and commission rules remain in force. No DDL, new data collection, external transfer, platform fee activation or hosting changes.
- V49 indexes `SELLER_PAYMENT_AUDIT(PAYMENT_ID, CREATED_AT)`. A pending generation needs one initial submission, one more submission than rejection, valid actor and transition evidence, and no confirmation. Existing source appends a UTR_SUBMITTED audit per new locked submission and skips exact buyer replay. Aggregate checks cannot detect every out-of-band alteration or deletion of paired events. Verify Oracle append-only permissions, retention, isolation, history and query plans; missing or inconsistent evidence requires reconciliation rather than a guessed revision.
- Both Seller Orders and Payments send the displayed revision. Missing or malformed revision disables decisions. Unverified payment evidence remains separate from COD; recovery reads status without automatically replaying a mutation. Prior local Java/H2 and synthetic browser validation did not prove actual Oracle or authenticated transaction behavior. Revalidate this exact forward candidate on main.
- Coordinate strict API and both clients in a staged release; older clients must fail closed once the server requires revisions, and decision controls must not remain actionable during incompatible deployment or rollback. Never restore an unversioned writer or change financial history. Confirm the expected API contract, audit completeness and isolated Oracle replay before public release.
