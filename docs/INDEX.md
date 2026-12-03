# Documentation index

These documents describe current functionality and current technical contracts. They are maintained in place; do not create date-stamped implementation reports or duplicate feature plans.

| Document | Purpose |
|---|---|
| [README](../README.md) | Product summary, stack and repository map |
| [Architecture](../ARCHITECTURE.md) | System boundaries, hosting, modules and invariants |
| [All flows end-to-end](ALL-FLOWS-END-TO-END.md) | Deployment, authentication, OTP, OCR, marketplace, delivery, Daily Help and admin diagrams |
| [Portal-wise functional reference](PORTAL-FUNCTIONAL-REFERENCE.md) | Current role routes, portal capabilities and frontend/backend client map |
| [Current state](CURRENT-STATE.md) | Concise current product and integration state |
| [Clean-start simplification plan](CLEAN-START-SIMPLIFICATION-PLAN.md) | Proposed codebase cleanup, delivery-task rules, loophole fixes and safe fresh-schema strategy |\n| [Clean-start source inventory](CLEAN-START-SOURCE-INVENTORY.md) | Initial source-verified delivery workflow, compatibility and deletion-proof inventory; remaining Workstream 0 scope is explicit |
| [Buyer and Daily Help](BUYER-AND-DAILY-HELP.md) | Current buyer journeys, checkout, tracking, returns and Daily Help |
| [Seller operations](SELLER-OPERATIONS.md) | Current seller onboarding, CRM, OCR, catalogue, orders, complaints and returns |
| [Financial and order commerce](FINANCIAL-AND-ORDER-COMMERCE.md) | Current money flow, immutable snapshots, billing, refunds and tax boundaries |
| [API](API.md) | Backend routes, DTOs, auth and request/response contracts |
| [Database](DATABASE.md) | Oracle entities, Flyway schema and migration safety |
| [Security and compliance](SECURITY-AND-COMPLIANCE.md) | Current security controls, privacy boundaries and compliance dependencies |
| [Testing and release](TESTING-AND-RELEASE.md) | Current test strategy, staging safety and deployment verification |
| [Maps cost controls](MAPS_API_COST_OPTIMIZATION.md) | Current map loading, routing and usage-cost controls |
| [Tracking sponsor](TRACKING-SPONSOR-SETUP.md) | Optional Buyer order-tracking sponsorship configuration |
| [Development](DEVELOPMENT.md) | Local development and coding workflow |
| [E2E testing](../E2E_TESTING.md) | Test harness operation and safety |

## Documentation rules

- Describe only behavior present in current source or clearly label configuration-dependent behavior.
- Do not include PR numbers, commit dates, historical implementation timelines or old test/deployment results in functional references.
- Keep one canonical reference per domain; update it when code changes.
- Keep API and database docs technical; keep product docs focused on what each role can do.
- Remove obsolete flows and superseded designs rather than preserving them as active functionality.
- Separate source implementation, automated test evidence, hosted runtime evidence and legal/provider approval.
