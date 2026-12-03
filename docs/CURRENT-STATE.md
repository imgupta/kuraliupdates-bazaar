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

## Seller financial admin (PR #478 merged and deployed)

PR #478 adds all-period seller reconciliation summaries, read-only reconciliation issue detection, cross-page CSV export, audited draft/approval screens for seller tax-profile versions, tax rules, buyer and seller platform fee configuration, invoice tax metadata and linked commercial debit notes. Approval does not activate new financial rules. Existing V64 seller platform-fee rules preserve their active/inactive state and are labelled LEGACY_ACTIVE/LEGACY_INACTIVE. Seller invoices remain commercial statements with tax status NOT_ASSESSED; statutory GST invoicing is not enabled. Billing email remains NOT_ENABLED because hosted billing sender/provider configuration and a dedicated worker have not been verified.

**Observed hosted state on 1 December 2026:** Render backend deployment `dep-dc79acpsrm7s73cmi4u0` is live on merge SHA `e2a51b8087a340dedf33cfcd7114b68ecd8d7d0c`. Render reports the backend region as Singapore. Startup logs show Oracle Autonomous Database in `ap-mumbai-1`; Flyway validated 70 migrations and successfully applied V69, bringing schema `ADMIN` to version 69. The V69 migration ran automatically during backend startup after the PR merge; it was not manually invoked. No later migration or manual database write is authorized by this status update. The isolated Oracle expiry-cleanup race and multi-seller rollback workflow passed (GitHub Actions run `46618238352`). These checks do not prove a full production backup/restore, complete endpoint/role IDOR coverage, provider delivery, or legal approval.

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


## Buyer UI consolidation (plan PR3 + PR4)

The Buyer experience now exposes Shop, Daily Help, Orders, Account and Help through a mobile-first navigation surface. Catalogue, cart/checkout, order and account modules have public bounded-context entry points. Buyer order history uses a shared grouped-order view model that preserves seller-specific status and payment state within a multi-seller checkout. The implementation is presentation-only: no payment/refund, auth/session/OTP, fee/tax, seller billing or backend API semantics are changed. See [UI refactor parity matrix](UI-REFACTOR-PARITY-MATRIX.md).


## Clean-start simplification

The implementation plan is maintained in [Clean-start simplification plan](CLEAN-START-SIMPLIFICATION-PLAN.md). Delivery uses one persisted route per rider with multiple compatible buyer orders, not a one-order-per-agent limit. PR1 implements configurable route capacity, agent-level claim/pickup/completion serialization, persisted route headers/order links/ordered stops, ETA-gap gating and the rider route UI. V70/V71 are forward-only source migrations and have not been applied to Oracle. No database reset, live data change or deployment has been performed. The complete identity/catalogue/order compatibility deletion audit and isolated Oracle rehearsal remain outstanding.


## Clean-start implementation inventory (PR1 in progress)

The initial source-verified delivery and compatibility inventory is maintained in [Clean-start source inventory](CLEAN-START-SOURCE-INVENTORY.md). It records current delivery claim/OTP/payout behavior, concurrency and query gaps, candidate deletions with proof still required, and unresolved owner decisions. This is an initial delivery-focused Workstream 0 inventory, not a complete codebase-wide deletion manifest. PR1 now includes source changes for agent-level claim serialization, configurable route capacity and road-route/detour checks for independent checkout additions. V70 is forward-only and has not been applied to Oracle; persisted route headers, route-order links, ordered stop projection, Admin ETA-gap control and route-stop UI are implemented on PR1. V71 remains unapplied; route sequence is deterministic rather than navigation-optimized, and no customer SLA deadline is modeled.
