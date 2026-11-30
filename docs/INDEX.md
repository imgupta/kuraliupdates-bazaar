# Documentation index

Start with these maintained sources:

| Document | Purpose |
|---|---|
| [README](../README.md) | Product, stack, repository map and local setup |
| [Architecture](../ARCHITECTURE.md) | Runtime, boundaries, invariants and security principles |
| [Current state](CURRENT-STATE.md) | Latest implementation status, release caveats and prioritized backlog |
| [Buyer and Daily Help](BUYER-AND-DAILY-HELP.md) | Buyer portal, catalogue, tracking, seller-direct payments, Daily Help discovery, booking, provider lifecycle and launch boundaries |
| [Seller operations](SELLER-OPERATIONS.md) | Seller onboarding, CRM, business management, portal workflows and source inventory |
| [Financial and order commerce](FINANCIAL-AND-ORDER-COMMERCE.md) | Immutable order financial contract, seller statements, reconciliation, credit notes, refunds and order lifecycle |
| [Security and compliance](SECURITY-AND-COMPLIANCE.md) | Data ownership, authorization, DPDP, India marketplace obligations and security hardening |
| [Testing and release](TESTING-AND-RELEASE.md) | Staging regression, E2E fixtures, variables and release evidence requirements |
| [API](API.md) | Domain API index and contract maintenance |
| [Database](DATABASE.md) | Flyway migration facts and Oracle operational safety |
| [Engineering handoff](CHATGPT-CONTINUATION.md) | Current continuation notes and next engineering actions |
| [Implementation baseline](IMPLEMENTATION-BASELINE-2026-11.md) | Consolidated November 2026 baseline |
| [Deployment](../DEPLOYMENT.md) | Vercel/Render release, environment and rollback gates |
| [Development](DEVELOPMENT.md) | Coding practices |
| [E2E testing](../E2E_TESTING.md) | Test modes and safety boundaries |

## Maintenance rules
- Keep one canonical document per functional domain; update it rather than creating another overlapping plan.
- Keep CURRENT-STATE and CHATGPT-CONTINUATION dated and evidence-based.
- Mark historical checkpoints as historical; never present old CI/deployment status as current.
- Keep API and database reference documents focused on their respective contracts.
- Do not duplicate endpoint inventories or long logs across documents.
- Remove or correct superseded statements when source implementation changes.
