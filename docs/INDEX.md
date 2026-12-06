# Documentation index

This is the canonical map of maintained documentation. Markdown in this repository is the source of truth; update the existing domain reference when implementation changes instead of creating another overlapping feature document.

| Document | Purpose |
|---|---|
| [README](../README.md) | Product summary, stack, repository map and local quality gates |
| [Current state](CURRENT-STATE.md) | Concise source baseline, implemented capabilities, boundaries and open verification gates |
| [Architecture](../ARCHITECTURE.md) | Runtime topology, module boundaries, integrations and invariants |
| [Deployment](../DEPLOYMENT.md) | Vercel/Render/Oracle topology, configuration and release safety |
| [Portal functional reference](PORTAL-FUNCTIONAL-REFERENCE.md) | Routes, role capabilities and frontend/backend client map |
| [All flows end-to-end](ALL-FLOWS-END-TO-END.md) | Cross-role sequences for authentication, commerce, delivery, Daily Help and administration |
| [Buyer and Daily Help](BUYER-AND-DAILY-HELP.md) | Buyer discovery, checkout, tracking, returns and Daily Help journeys |
| [Seller operations](SELLER-OPERATIONS.md) | Seller onboarding, CRM, catalogue, orders, complaints, returns and billing workflows |
| [Financial and order commerce](FINANCIAL-AND-ORDER-COMMERCE.md) | Seller-direct payment, immutable snapshots, fees, commission, refunds, billing and tax boundaries |
| [API](API.md) | Backend routes, DTOs, authentication and request/response contracts |
| [Validation reference](VALIDATION-REFERENCE.md) | UI input rules, backend DTO/service validation, validation parity and known gaps |
| [Database](DATABASE.md) | Oracle entities, Flyway migration inventory and schema safety |
| [Security and compliance](SECURITY-AND-COMPLIANCE.md) | Security controls, privacy boundaries and compliance dependencies |
| [Testing and release](TESTING-AND-RELEASE.md) | Test strategy, staging safety and deployment verification |
| [Development](DEVELOPMENT.md) | Local development and coding workflow |
| [Maps cost controls](MAPS_API_COST_OPTIMIZATION.md) | Map loading, routing and usage-cost controls |
| [Tracking sponsor setup](TRACKING-SPONSOR-SETUP.md) | Optional Buyer order-tracking sponsorship |
| [Workstream 0 audit](CLEAN-START-WORKSTREAM-0-AUDIT.md) | Cross-domain source inventory and deletion-proof register; candidates are not deletion authorization |
| [Backend lifecycle/schema audit](CLEAN-START-BACKEND-LIFECYCLE-AND-SCHEMA-AUDIT.md) | Identity, delivery/order lifecycle and schema ownership crosswalk |
| [Frontend API dependency matrix](CLEAN-START-FRONTEND-DEPENDENCY-MATRIX.md) | Domain API ownership, DTO compatibility and retired-facade proof |
| [Clean-start simplification plan](CLEAN-START-SIMPLIFICATION-PLAN.md) | Remaining simplification goals, sequencing and safety gates |
| [Codebase documentation standard](CODEBASE-DOCUMENTATION-STANDARD.md) | Required source/evidence distinction and documentation maintenance rules |
| [Engineering operating standard](ENGINEERING-OPERATING-STANDARD.md) | Engineering, security, review and release governance |
| [India PR governance](INDIA-PR-GOVERNANCE.md) | Mandatory PR assessment and India-specific governance |
| [E2E testing](../E2E_TESTING.md) | Browser test harness, staging safeguards and synthetic fixture rules |

## Maintenance rules

- Describe implemented behavior from current source; label configuration-dependent behavior and plans explicitly.
- Keep product behavior in role/domain references, API contracts in API.md, and persistence contracts in DATABASE.md.
- Keep audits as evidence registers only while they contain unique, current findings or unresolved proof requirements.
- Do not preserve stale PR status, old branch baselines or historical test results in current functional references.
- Do not delete migrations, security boundaries, compatibility paths, or financial/audit records merely because they appear old. Require consumer/data proof.
- Distinguish source implementation, automated test evidence, hosted runtime evidence and legal/provider approval.


## Source traceability rule

For each material feature, keep the end-to-end sequence in [All flows end-to-end](ALL-FLOWS-END-TO-END.md), exact controller paths in [API](API.md), persistence/migration details in [Database](DATABASE.md), role/component ownership in [Portal functional reference](PORTAL-FUNCTIONAL-REFERENCE.md), and money movement/snapshot rules in [Financial and order commerce](FINANCIAL-AND-ORDER-COMMERCE.md). Update these canonical references in the same PR as code. Do not create a second feature document when one of these already owns the subject.


## Historical audit interpretation

Documents with an explicit historical snapshot banner preserve evidence and unresolved proof requirements from their stated source baseline. They are not authoritative descriptions of current behavior. Current implementation references are `CURRENT-STATE.md`, `ALL-FLOWS-END-TO-END.md`, `API.md`, `DATABASE.md`, `PORTAL-FUNCTIONAL-REFERENCE.md` and the applicable buyer/seller/finance/security domain references.
