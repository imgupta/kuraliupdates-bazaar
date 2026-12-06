# KuraliUpdates Bazaar

KuraliUpdates is a Kurali, Punjab hyperlocal marketplace with two customer journeys:

- **Online Shop:** browse local seller products, compare offers, bargain where enabled, checkout and track seller-fulfilled orders.
- **Daily Help:** discover services, book professional availability and manage the start/completion lifecycle.

The web experience has Buyer, Seller, Delivery, Daily Help Professional and Admin role portals. They share a React application/runtime and a Spring Boot modular-monolith backend.

## Current technology

- Frontend: React 19, TypeScript, Vite and Tailwind
- Hosting: Vercel static web builds, including role-specific portal builds
- Backend: Java / Spring Boot REST API, Dockerized on Render
- Database: Oracle Autonomous Database; Flyway owns schema evolution
- External services: Resend email, MSG91 SMS, optional Google Cloud Vision OCR, ClamAV malware scanning
- Maps: OpenStreetMap fallback; Google Routes integration when configured

## Request path

Browser → Vercel web app → same-origin `/api/v1` rewrite (unless an explicit API base URL is configured) → Render Spring Boot API → Oracle.

The owner-designated hosted environment is shared staging. Do not infer a separate production environment from provider labels or custom domains.

## Business and data boundaries

- Grocery product payments are buyer-to-seller direct; KU does not collect or escrow product funds.
- Seller commission, platform charges, delivery classification and tax components are separate financial concepts. Rule approval does not itself activate a rule.
- Product GST is separate from KU commission and tax on KU commission; tax activation requires approved configuration and CA/legal review.
- Seller invoice OCR suggests candidate product lines only. Seller review and confirmation are required before catalogue/inventory updates.
- Seller-uploaded documents are private and must pass malware scanning.
- Historical financial snapshots are immutable; corrections are recorded as linked adjustments, reversals or credits.
- Seller billing statements are not statutory GST invoices unless separately classified and approved as such.

## Repository map

- `src/` — React web app, role portals and domain API clients
- `backend-java-spring/` — Spring Boot API, services, repositories and Flyway migrations
- `docs/INDEX.md` — canonical documentation index
- `docs/CURRENT-STATE.md` — current source-backed product and engineering state
- `docs/PORTAL-FUNCTIONAL-REFERENCE.md` — role routes and capabilities
- `docs/API.md`, `docs/DATABASE.md` — API and persistence contracts
- `docs/CLEAN-START-WORKSTREAM-0-AUDIT.md` — cross-domain compatibility/deletion-proof inventory
- `ARCHITECTURE.md`, `DEPLOYMENT.md` — architecture and hosting

## Local quality gates

```bash
npm install
npm run lint
npm run build

cd backend-java-spring
mvn clean verify
```

## Engineering rules

- React is the web frontend; do not introduce Angular.
- Backend is a modular monolith, not independently deployed domain microservices.
- Controllers own HTTP/auth/validation; services own use cases and transactions; repositories own persistence.
- Flyway owns schema changes. Never edit an applied migration or reuse a version.
- Server-side authorization and ownership checks are authoritative.
- Never log OTPs, session secrets, provider credentials or private documents.
- Distinguish source implementation, automated tests, hosted runtime verification and legal/provider approval.

For the maintained documentation set, start at [docs/INDEX.md](docs/INDEX.md).
