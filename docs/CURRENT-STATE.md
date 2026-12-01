# Current product and system state

## Product

KuraliUpdates currently provides Online Shop and Daily Help customer journeys through Buyer, Seller, Delivery, Daily Help Professional and Admin web portals.

## Architecture

- React 19 / TypeScript / Vite web application served by Vercel.
- Vercel rewrites same-origin `/api/v1/*` requests to the Render-hosted Spring Boot REST service.
- Spring Boot is a modular monolith running in Docker on Render.
- Oracle Autonomous Database is the system of record; Flyway owns schema evolution.
- Owner-designated hosted environment is shared staging; a separate production environment is not established by repository documentation.

## Current integrations

- Email OTP and delivery handover email: Resend.
- SMS OTP: MSG91.
- Seller purchase invoice OCR: optional Google Cloud Vision; local PDF text extraction is used first where available.
- Seller document and invoice malware scanning: ClamAV; scanner failure is fail-closed.
- Maps: OpenStreetMap fallback; Google Routes-dependent road routing requires configuration.

## Functional capabilities

Buyer discovery/checkout/tracking/support/returns; seller onboarding/CRM/catalogue/orders/payments/complaints/returns/invoice OCR/financial statements; delivery assignment and OTP handover; Daily Help booking/availability/start/completion; admin operations and financial reconciliation/reporting are described in [All flows](ALL-FLOWS-END-TO-END.md).

## Seller financial admin (PR3 branch source state)

The PR3 branch adds all-period seller reconciliation summaries, read-only reconciliation issue detection, cross-page CSV export, audited draft/approval screens for seller tax-profile versions, tax rules, buyer and seller platform fee configuration, invoice tax metadata columns and linked commercial debit notes. Approval does not activate new financial rules. Existing V64 seller platform-fee rules preserve their active/inactive state and are labelled LEGACY_ACTIVE/LEGACY_INACTIVE. The invoice remains a commercial statement with tax status NOT_ASSESSED. Billing email delivery remains NOT_ENABLED because hosted billing sender/provider configuration and a dedicated worker have not been verified. These are source changes only until the PR is merged, the V69 migration is separately approved/applied, and runtime behavior is independently verified.

## Important boundaries

- Grocery payment is buyer-to-seller direct; KU does not collect or settle product funds.
- Seller-executed refunds are recorded by KU but external settlement is not independently verified.
- OCR suggestions require seller confirmation.
- Seller PDF statements are commercial statements, not GST invoices.
- Outbox PENDING is not proof of email delivery.
- Draft tax/fee configuration is not approval or activation.
- Source code does not prove hosted provider configuration, Oracle migration state, deployment health, data residency or legal compliance.

## Daily Help buyer experience

See [Daily Help buyer experience](DAILY-HELP-BUYER-EXPERIENCE.md) for the current buyer booking journey, availability semantics, OTP visibility and UX constraints.

## Buyer launch readiness

See [Buyer launch readiness audit](BUYER-LAUNCH-READINESS-AUDIT.md) for the current source/evidence separation and the explicit public-launch blockers. Source documentation and passing code checks alone do not approve public launch.

## Current UI foundation and multi-order audit

See [PR1 shared UI foundation and multi-order audit](PR1-FOUNDATION-AND-MULTI-ORDER-AUDIT.md) for the source-backed frontend boundary inventory, design-token foundation and multi-seller checkout audit.

## Maintained references

[Architecture](../ARCHITECTURE.md) · [Deployment](../DEPLOYMENT.md) · [All flows](ALL-FLOWS-END-TO-END.md) · [API](API.md) · [Database](DATABASE.md) · [Buyer and Daily Help](BUYER-AND-DAILY-HELP.md) · [Seller operations](SELLER-OPERATIONS.md) · [Financial and order commerce](FINANCIAL-AND-ORDER-COMMERCE.md) · [Security](SECURITY-AND-COMPLIANCE.md) · [Testing and release](TESTING-AND-RELEASE.md)
