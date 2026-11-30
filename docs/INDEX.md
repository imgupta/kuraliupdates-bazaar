# Documentation index

Start with these maintained sources:

| Document | Purpose |
|---|---|
| [README](../README.md) | Product, stack, repository map and local setup |
| [Architecture](../ARCHITECTURE.md) | Runtime, boundaries, invariants and security principles |
| [Security release checkpoint — 22 Nov 2026](SECURITY-RELEASE-2026-11-22.md) | PR #382 deployment/migration evidence, CI failures, release gates and overall pending register |
| [Admin MFA future hardening](ADMIN-MFA-FUTURE-HARDENING.md) | Deferred MFA security improvements, priorities, implementation sequence and acceptance criteria |
| [Current state](CURRENT-STATE.md) | Latest implementation status, release caveats and prioritized backlog |
| [Seller registration redesign](SELLER-REGISTRATION-REDESIGN.md) | Approved target UX, radius, multilingual, compliance, APIs, backlog and release gates |
| [Seller onboarding](SELLER-ONBOARDING.md) | Current seller registration, document storage, admin approval and compliance workflow |
| [Assisted seller onboarding CRM](SELLER-ONBOARDING-CRM-IMPLEMENTATION.md) | Lead capture, dual OTP, callback consent and admin CRM |
| [Customer and seller registration OTP administration](SELLER-REGISTRATION-OTP-ADMIN.md) | Independent admin switches for buyer and seller signup email/mobile OTP |
| [Registration OTP audit history](REGISTRATION-OTP-AUDIT-HISTORY.md) | Admin change audit trail, endpoint and release acceptance checks |
| [Deployment](../DEPLOYMENT.md) | Vercel/Render release, environment and rollback gates |
| [API](API.md) | Domain API index and contract maintenance, including financial reconciliation and refund routes |
| [Buyer portal experience](BUYER-PORTAL-EXPERIENCE.md) | Maintained buyer screen, interaction, checkout and responsive UX specification |
| [Buyer payment lifecycle](BUYER-PORTAL-PAYMENT-LIFECYCLE.md) | Seller-direct UPI/COD payment, confirmation, expiry and refund boundaries |
| [All flows end-to-end](ALL-FLOWS-END-TO-END.md) | Cross-product workflows for auth, Buyer, Seller, checkout, bargaining, payments/refunds, Delivery, Daily Help, Admin, privacy, APIs, data model and diagrams |
| [Daily Help end-to-end design](DAILY-HELP-END-TO-END.md) | Buyer/provider/admin workflows, REST API, Oracle data model, class and sequence diagrams, security and troubleshooting |
| [Database](DATABASE.md) | Flyway migration facts and Oracle operational safety |
| [Development](DEVELOPMENT.md) | Coding practices |
| [E2E testing](../E2E_TESTING.md) | Test modes and safety boundaries |
| [Staging regression](STAGING-REGRESSION-TESTS.md) | Read-only and synthetic workflow regression checklist |
| [Frontend boundaries](FRONTEND-DOMAIN-BOUNDARIES.md) | Domain API/context dependency map |
| [Micro-frontend build strategy](MICROFRONTEND-BUILD-STRATEGY.md) | Existing role portal build/quota strategy |
| [Engineering handoff](CHATGPT-CONTINUATION.md) | Short continuation notes |

| [Order financial contract](ORDER-FINANCIAL-CONTRACT.md) | Financial component vocabulary, party roles, approval lifecycle and CA/business decisions |
| [Seller billing completion](SELLER-BILLING-COMPLETION.md) | Seller statement lifecycle, invoice and reconciliation operational boundaries |
| [Seller experience design system](SELLER-EXPERIENCE-DESIGN-SYSTEM.md) | Seller UI interaction and responsive design rules |
| [Seller portal source inventory](SELLER-PORTAL-SOURCE-INVENTORY.md) | Source-to-route/API inventory and remaining ownership/security audit gaps |
| [Seller billing and financial reference](SELLER-REVENUE-BILLING-IMPLEMENTATION-PLAN.md) | Completed financial PR1–PR4 design, accounting boundaries and remaining release gates |

## Maintenance rules
- Keep architecture and README concise; put detailed workflow steps in the relevant runbook.
- Keep CURRENT-STATE and CHATGPT-CONTINUATION dated and evidence-based.
- Mark historical checkpoints as historical; never present old CI/deployment status as current.
- Do not duplicate endpoint inventories or long logs across documents.
- Remove or correct superseded statements when source implementation changes.

