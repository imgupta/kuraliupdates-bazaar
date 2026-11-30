# Documentation index

Start with the source-backed maintained references:

| Document | Purpose |
|---|---|
| [README](../README.md) | Product, stack, repository map and local setup |
| [Architecture](../ARCHITECTURE.md) | Runtime, boundaries, invariants and security principles |
| [Current state](CURRENT-STATE.md) | Latest implementation status, release caveats and prioritized backlog |
| [Portal functional reference](PORTAL-FUNCTIONAL-REFERENCE.md) | Buyer, Seller, Delivery, Daily Help professional and Admin portal capabilities and cross-portal workflows |
| [Buyer and Daily Help UX detail](BUYER-AND-DAILY-HELP.md) | Detailed buyer UX and Daily Help experience source material; use portal reference for current cross-role map |
| [Seller operations](SELLER-OPERATIONS.md) | Seller onboarding, CRM, business management, portal workflows and source inventory |
| [Financial and order commerce](FINANCIAL-AND-ORDER-COMMERCE.md) | Immutable order financial contract, seller statements, reconciliation, credit notes, refunds and order lifecycle |
| [Backend API reference](API.md) | Controller route inventory, authentication boundaries and verified request/response examples |
| [Database and schema reference](DATABASE.md) | Entity/table map, migration chronology, financial schema and exhaustive-catalogue completion gates |
| [Security and compliance](SECURITY-AND-COMPLIANCE.md) | Data ownership, authorization, DPDP, India marketplace obligations and security hardening |
| [Testing and release](TESTING-AND-RELEASE.md) | Staging regression, E2E fixtures, variables and release evidence requirements |
| [Engineering handoff](CHATGPT-CONTINUATION.md) | Current continuation notes and next engineering actions |
| [Implementation baseline](IMPLEMENTATION-BASELINE-2026-11.md) | Consolidated November 2026 baseline (historical) |
| [Deployment](../DEPLOYMENT.md) | Vercel/Render release, environment and rollback gates |
| [Development](DEVELOPMENT.md) | Coding practices |
| [E2E testing](../E2E_TESTING.md) | Test modes and safety boundaries |

## Documentation maintenance rules
- Update canonical functional, API and schema references in the same PR as material portal/API/persistence changes.
- Treat source code and migrations as authoritative; do not use old implementation plans as proof of current behavior.
- Label source implementation, automated test evidence, deployment/runtime verification and plans separately.
- Do not infer database migration application from merge status.
- Do not invent DTO fields, response properties, authorization rules, schema constraints or runtime provider behavior.
- Retain historical audit/release evidence only where it explains a decision or unresolved risk; do not present historical reports as current functional specifications.
- Delete superseded documents only after their unique requirements/evidence have been migrated and inbound links corrected.
