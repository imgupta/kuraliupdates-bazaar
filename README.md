# KuraliUpdates Bazaar

KuraliUpdates is a Kurali, Punjab hyperlocal marketplace with two customer journeys:

- **Online Shop:** browse local seller products, compare offers, bargain where enabled, checkout and track seller-fulfilled orders.
- **Daily Help:** discover services, book professional availability and manage the start/completion lifecycle.

The web experience has Buyer, Seller, Delivery, Daily Help Professional and Admin role portals. They share a React application/runtime and a Spring Boot modular-monolith backend.

## Current technology

- Frontend: React 19, TypeScript, Vite and Tailwind
- Hosting: Vercel static web apps
- Backend: Java / Spring Boot REST API, Dockerized on Render
- Database: Oracle Autonomous Database; Flyway migrations
- External services: Resend email, MSG91 SMS, optional Google Cloud Vision OCR, ClamAV malware scanning
- Maps: OpenStreetMap fallback; Google Routes integration when configured

## Request path

Browser → Vercel web app → Vercel same-origin `/api/v1` rewrite → Render Spring Boot API → Oracle.

The owner-designated hosted environment is shared staging. Do not infer a separate production environment from provider labels or custom domains.

## Business boundaries

- Grocery product payments are buyer-to-seller direct; KU does not collect or escrow product funds.
- Product GST is separate from KU commission and tax on KU commission. Tax/fee activation requires approved configuration and CA/legal review.
- Seller invoice OCR suggests candidate product lines only. Seller review and confirmation are required before catalogue/inventory updates.
- Seller-uploaded documents are private and must pass malware scanning.
- Historical financial snapshots are immutable; corrections are recorded as linked adjustments, reversals or credits.

## Repository map

- `src/` — React web app and role portals
- `backend-java-spring/` — Spring Boot API, Dockerfile, services and Flyway migrations
- `docs/ALL-FLOWS-END-TO-END.md` — end-to-end architecture and sequence diagrams
- `docs/API.md`, `docs/DATABASE.md` — API and schema reference
- `docs/` — maintained product, security, testing and operational references
- `ARCHITECTURE.md` — architecture overview and invariants
- `DEPLOYMENT.md` — Vercel/Render/Oracle topology and release process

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
