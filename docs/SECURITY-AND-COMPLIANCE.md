# Security, privacy and India compliance — consolidated reference

> Consolidates data ownership, DPDP, marketplace/legal register and web-security status. These are engineering and readiness references, not legal advice or proof of compliance. Obtain qualified counsel/CA/CS review for statutory decisions.



---

## Source: `DATA-OWNERSHIP-MATRIX.md`

# KuraliUpdates Data Ownership and Transaction Matrix

**Status:** Phase 0 proposed ownership only; exact table inventory pending.  
**Date:** 2026-11-03

## Purpose

This is the proposed ownership model, not proof that current Oracle tables/entities have been exhaustively mapped. Populate exact names, readers, writers and Flyway versions from source/schema before moving persistence code.

## Proposed ownership

| Data group | Proposed owner | Boundary | Exact entity/table mapping |
|---|---|---|---|
| Accounts, credentials, OTP, roles, sessions, account links | Identity | Identity lifecycle | Pending |
| Seller CRM lead/callback/assignment/call notes | Decide by lifecycle: prospect CRM vs merchant profile | Separate prospect from authenticated account | Pending |
| Seller business profile, onboarding, compliance and documents | Marketplace | Merchant profile/eligibility | Pending |
| Products, categories, inventory, prices, availability | Marketplace | Catalogue and stock truth | Pending |
| Bargain conversations and offers | Marketplace | Negotiation before acceptance | Pending |
| Accepted offer/item snapshots, carts, orders, suborders/status | Orders | Commercial agreement and order lifecycle | Pending |
| Payment references, refund cases/audit/reconciliation, commissions/fees | Orders | Grocery financial state; seller-direct refund retained | Pending |
| Agent operations, approvals, assignments, tracking and delivery OTP | Delivery | Fulfillment execution | Pending |
| Provider services, areas, slots, bookings, jobs, OTP and earnings | Daily Help | Service booking/job lifecycle | Pending |
| Notification attempts/provider receipts | Shared adapter or owning domain for durable business audit | Delivery telemetry is not business state | Pending |
| Admin audit events | Owning domain for business mutation; shared security audit for access events | Explicit retention/ownership | Pending |

## Transaction and consistency rules

- One domain owns each write model and authoritative state transition.
- A transaction may update multiple tables only within one domain, except a documented legacy exception with owner and removal date.
- No cross-domain repository writes; use the owning domain's application contract.
- Orders preserves accepted product, price, tax, discount and bargain snapshots.
- Delivery completion does not directly update Orders tables; Orders validates an idempotent outcome command/event.
- Seller-direct refunds remain seller-to-customer. Orders tracks the platform case/reconciliation; no platform-held seller reserve is introduced.
- Daily Help payment/settlement ownership remains unresolved until current code is traced.
- Use outbox/idempotency when an event must reliably follow a local commit. No Kafka/distributed transaction in the initial modular monolith.

## Required fields for the completed inventory

For every table/entity record schema.table, entity class, Flyway migration, owner, current read/write call sites, foreign keys/cascades/triggers/sequences, transaction methods/isolation/locking, PII/financial/document classification, retention, indexes/query hotspots, migration/rollback plan, tests and synthetic fixture dependencies.

## Audit method

1. Enumerate JPA entities and explicit table mappings.
2. Enumerate repositories, native SQL, JDBC and EntityManager usage.
3. Find every call site and distinguish reads from writes.
4. Enumerate Flyway scripts and map DDL/data changes to entities.
5. Inspect foreign keys and constraints; do not infer only from Java annotations.
6. Inspect transactional services and cross-domain orchestration.
7. Use approved read-only schema metadata access only; never expose credentials or customer data.
8. Mark dynamic SQL or unresolved access as unknown, not guessed.

## Exit gate

No persistence refactor or service extraction until every table has one proposed owner, all current writers are identified, cross-domain transactions are documented and migration/rollback is reviewed. This matrix remains incomplete until that evidence exists.


## Source-confirmed JPA entity/table names

The following explicit `@Table` mappings were inspected from the current Java entity source. Proposed ownership is provisional until every repository call, migration and database constraint is mapped.

| Entity | Table | Proposed owner |
|---|---|---|
| AuthOtpEntity | `AUTH_OTPS` | Identity |
| UserEntity | `USERS` | Identity |
| UserSessionEntity | `USER_SESSIONS` | Identity |
| UserAddressEntity | `USER_ADDRESSES` | Identity/profile ownership decision |
| SellerEntity | `SELLERS` | Marketplace |
| SellerDocumentEntity | `SELLER_DOCUMENTS` | Marketplace |
| SellerRegistrationDraftEntity | `SELLER_REGISTRATION_DRAFTS` | Marketplace onboarding; Identity auth |
| SellerServiceAreaConfigEntity | `SELLER_SERVICE_AREA_CONFIG` | Marketplace |
| SellerServiceAreaConfigHistoryEntity | `SELLER_SERVICE_AREA_CONFIG_HISTORY` | Marketplace |
| ProductEntity | `PRODUCTS` | Marketplace |
| BillDiscountEntity | `BILL_DISCOUNTS` | Marketplace (seller pricing) |
| OrderEntity | `ORDERS` | Orders |
| OrderItemEntity | `ORDER_ITEMS` | Orders |
| DeliveryAgentEntity | `DELIVERY_AGENTS` | Delivery |
| DailyHelpServiceEntity | `DAILY_HELP_SERVICES` | Daily Help |
| DailyHelpProfessionalEntity | `DAILY_HELP_PROFESSIONALS` | Daily Help profile; Identity link |
| DailyHelpProfessionalSlotEntity | `DAILY_HELP_PROFESSIONAL_SLOTS` | Daily Help |
| DailyHelpBookingEntity | `DAILY_HELP_BOOKINGS` | Daily Help |
| SearchTrendEntity | `SEARCH_TRENDS` | Analytics/platform capability; owner to decide |

### Observed relationship hints

- `ORDERS` references `SELLERS` and `DELIVERY_AGENTS`; it also owns child `ORDER_ITEMS`, which references `PRODUCTS`.
- `DAILY_HELP_BOOKINGS` references `DAILY_HELP_SERVICES` and `DAILY_HELP_PROFESSIONALS`; slots reference professionals.
- `BILL_DISCOUNTS` references `SELLERS`; `PRODUCTS` references `SELLERS`.
- These JPA joins are not a substitute for verifying Oracle foreign keys, cascade rules, triggers or migration DDL.

## Flyway source inventory observed

Migration files present in the tree:
- Java migrations V14–V22 (including negotiation, E2E tagging, role profile linking, admin permissions, seller/rider availability, multi-seller delivery, pickup/payout snapshots, OTP resend timeout, bargain/notifications).
- SQL migrations V22_1–V30 (seller compliance/documents, seller service-area config/history, registration drafts, malware quarantine, onboarding leads, OTP admin config/audit and seller OTP type constraint).

The actual V1–V13 baseline and any out-of-band schema changes must be checked against the deployed Oracle schema; do not infer runtime migration status from file presence.

## Confirmed cross-domain persistence coupling

- `OrderService` directly injects SellerRepository and ProductRepository while creating orders; this violates the desired Orders -> Marketplace contract boundary.
- `SellerService` directly injects OrderRepository.
- `DeliveryService` directly injects OrderRepository.
- `AuthService` directly injects SellerRepository, DeliveryAgentRepository and DailyHelpProfessionalRepository in addition to Identity repositories.
- These are priority BE-0 call sites. Determine exact read/write methods and transaction scopes before creating packages or ArchUnit rules.

This is not a complete reader/writer matrix. Repository method usage, native SQL/JdbcTemplate, Flyway DDL, Oracle FK/trigger metadata, transaction propagation and data classification remain open.


## Admin controller cross-domain access observed

The inspected AdminController directly uses Identity (UserRepository), Marketplace (SellerRepository, SellerDocumentRepository, ProductRepository), Orders (OrderRepository), Delivery (DeliveryAgentRepository), analytics (SearchTrendRepository), Daily Help (DailyHelpProfessionalRepository) and JdbcTemplate. This is an admin read/command surface in the current monolith, but must not become shared domain persistence in the target architecture. Preserve the admin API while delegating each operation to an owning domain application service/query contract. The domain performing a business mutation should emit its audit event.

## Financial contract ownership checkpoint — G1

The shared vocabulary and configuration contract is in [Order Financial Contract](ORDER-FINANCIAL-CONTRACT.md). Proposed ownership: Orders owns order-time financial snapshots/components and append-only order/refund adjustment references; Marketplace owns product tax metadata and seller legal/tax profile source data; Delivery owns operational pricing/provider assignment, while Orders references the approved financial supplier classification; seller billing remains within the current seller-billing application boundary pending complete writer/read mapping. This is a contract-level assignment, not package extraction or proof that all cross-domain JDBC/JPA coupling has been removed. G1 moves no persistence ownership.



---

## Source: `INDIA-DPDP-AND-MARKETPLACE-IMPLEMENTATION.md`

# India Privacy, Data Governance and Marketplace Compliance Implementation

**Baseline:** 16 November 2026. **Status:** Engineering controls introduced; not legal certification or proof of deployment/provider configuration.

## Legal calendar
- DPDP Act 2023 / Rules 2025: Gazette commencement is phased. Rule 4 has a one-year commencement date (13 Nov 2026); the principal Data Fiduciary obligations and Rules 3, 5–16, 22 and 23 are scheduled for 13 May 2027. Verify Gazette notifications and corrigenda at release.
- Consumer Protection (E-Commerce) Amendment Rules 2026: effective 1 Jan 2027. Marketplace controls include legal entity/contact/grievance disclosure, complaint acknowledgement within 48 hours and redressal within one month, NCH convergence, truthful search/ranking, sponsored listing labels, 30-day prior-price disclosures and annual dark-pattern self-audit/certificate.
- CERT-In Directions 2022: where applicable, specified incidents must be reported within six hours; covered entities must maintain ICT logs securely for a rolling 180 days within Indian jurisdiction and nominate a point of contact.
- FSS Act 2006 section 31: food business operators require applicable registration/licence. Applicability depends on activity and current FoSCoS eligibility, not a universal hard-coded FSSAI number rule.

## Engineering changes
- Adds database-backed privacy request register for ACCESS, CORRECTION, ERASURE, WITHDRAW_CONSENT and GRIEVANCE, with authenticated user ownership and 30-day operational target.
- Adds versioned privacy-notice acknowledgement record per user and language.
- Adds admin-only configuration storage for GST/FSSAI applicability categories, minimum age, minor-account policy and privacy/grievance contacts.
- Adds admin-only request triage endpoints and audit events.
- Defaults preserve current seller onboarding: GST not universally mandatory; FSSAI categories are configurable and must be interpreted against actual food activity/licence class.
- Adds migration V40 for privacy/compliance tables and V41 for partner ward-number columns. V41 deliberately avoids the existing V23 seller-service-area migration version; duplicate Flyway versions prevent startup. Apply through Flyway; do not manually create production tables.

## Endpoints
- GET /privacy/notice-metadata — public notice version/contact metadata.
- POST /me/privacy/notice-acknowledgement — authenticated notice version/language acknowledgement.
- POST /me/privacy/requests and GET /me/privacy/requests — create and track a user's request.
- GET /admin/privacy/requests?status=OPEN and PUT /admin/privacy/requests/{id} — admin queue and triage.
- GET /admin/compliance/requirements and PUT /admin/compliance/requirements — admin configuration.

These endpoints create request and audit records; they do not themselves export, correct, erase or withdraw data. An operator must verify identity, map records across systems and complete the request subject to statutory retention/legal holds. Do not mark a request completed without evidence.

## Administrator configuration
KU_COMPLIANCE_CONFIG supports:
- SELLER_GST_REQUIRED (boolean)
- SELLER_GST_REQUIRED_CATEGORIES (comma-separated category codes)
- SELLER_FSSAI_REQUIRED_CATEGORIES (comma-separated category codes)
- MINIMUM_REGISTRATION_AGE (18–100)
- ALLOW_MINOR_REGISTRATION (boolean)
- PRIVACY_NOTICE_VERSION
- PRIVACY_CONTACT_EMAIL
- GRIEVANCE_CONTACT_EMAIL

GST/FSSAI settings are policy metadata in this release; seller registration/activation must consume them before treating a seller as compliant. GST is not universally compulsory for every seller; applicability depends on law, turnover, supply and category. FSSAI depends on actual food-business activity and licence/registration eligibility. Admin configuration cannot override statute.

Default minimum age is 18 and minor registration is disabled. Do not enable minors until verifiable parental consent and child-data safeguards are implemented. Age policy is not a substitute for reliable age assurance.

## Retention and data inventory decisions
| Data | Purpose | Control / decision |
|---|---|---|
| Name, email, phone | Account, contact, fulfilment | Keep only while purpose continues; erase/anonymise when no longer required, subject to claims |
| OTP | Contact verification | Hash, short expiry, bounded attempts; scheduled purge required |
| Sessions | Authentication | Current implementation stores bearer tokens; hash migration requires compatible rollout/forced re-auth |
| Addresses/coordinates | Delivery | Collect when needed; restrict access; avoid indefinite location history |
| Seller GST/FSSAI | Eligibility/tax/food compliance | Restrict access; verify applicable class and expiry |
| Seller documents | Verification/disputes | Private access, encryption, scan quarantine, download audit and deletion schedule |
| Security logs | Security/incident response | CERT-In 180-day India logs where applicable; DPDP one-year security logs where applicable |
| Orders/invoices/tax/disputes | Contract/statutory | Retain applicable statutory periods; account closure does not automatically erase them |

Do not use one blanket retention period. Approve a record-class schedule with counsel/CA and implement purge, backup expiry and legal holds.

## Infrastructure evidence still required
Source code cannot prove actual provider regions. Record primary/backup/export/diagnostic locations and retention for Oracle; runtime/log/backup/support locations for Render; build/runtime/edge logs and artifacts for Vercel; and data locations/subprocessors for email, SMS, maps, analytics and monitoring. Keep CERT-In covered logs in India for the required period. DPDP and CERT-In logs are distinct.

## Release gates
1. Apply V40 and V41 on isolated staging Oracle; verify Flyway has one migration per version, then prove migration/restart/recovery.
2. Add integration tests for ownership, admin authorization, validation, acknowledgement and config audit.
3. Connect the registration flow to the published privacy notice and authenticated rights endpoints; require acknowledgement at the appropriate point and retain notice version/language.
4. Verify seller registration and activation consume GST/FSSAI settings; block food-seller activation when applicable evidence is missing/expired and revalidate expiry.
5. Implement scheduled purge for OTPs and retention classes, with legal holds and audit evidence.
6. Implement token-hash migration with forced re-auth plan before changing sessions.
7. Verify provider/region/backup/log settings from provider consoles/contracts.
8. Publish full privacy notice, grievance officer and legal entity/address only after details are confirmed.
9. Test rights fulfilment end-to-end and retain proof; request triage alone is not fulfilment.
10. Obtain India counsel/CA/CS review before declaring compliance.

## Primary sources
- DPDP Rules Gazette: https://www.meity.gov.in/static/uploads/2025/11/53450e6e5dc0bfa85ebd78686cadad39.pdf
- DPDP Act commencement G.S.R. 843(E): https://egazette.gov.in/WriteReadData/2025/267647.pdf
- E-Commerce Amendment Rules Gazette: https://consumeraffairs.gov.in/public/upload/files/E%20Commerce%20Amendment%20Rules%202026_1789128659.pdf
- CERT-In Directions: https://www.cert-in.org.in/PDF/CERT-In_Directions_70B_28.04.2022.pdf
- FSSAI: https://fssai.gov.in/business/registration and https://fssai.gov.in/business/licensing



---

## Source: `INDIA-LEGAL-REGULATORY-AND-SECURITY-REGISTER.md`

# India Legal, Regulatory and Security Register — Phase 0

## 22 November 2026 — security implementation update (not legal sign-off)

PR #382 is merged and deployed to the owner-designated shared staging environment. Six Vercel web projects are READY and the Render backend is LIVE on merge SHA `65918519b5a17c51299e80545a77351216a5fdce`. Render logs confirm Flyway V43–V46 applied to Oracle schema ADMIN (v46).

The release added same-origin browser API proxying, HttpOnly Secure cookies, double-submit CSRF, session-token hashing at rest, browser idle/absolute expiry and rotation, OTP abuse limits, admin TOTP MFA/step-up, admin mutation audit events and security headers with CSP report-only. These are engineering controls, not proof of legal compliance.

**Current failed evidence:** main CI #45007469777 has two admin authorization E2E failures (expected 200, received 403) and six skipped tests; Oracle recovery run #45007469765 timed out before cleanup/rollback verification. Main-push ZAP was skipped; the pre-merge scan had 11 warnings and did not validate the new deployed edge headers.

**Superseding clarification for historical wallet/credential notes:** the current documented Oracle runtime path is walletless JDBC Thin TCPS (see README and deployment runbooks); do not describe wallet files as a current runtime dependency. The owner previously reported that credentials were rotated. Retain independently verifiable rotation/revocation and secret-only runtime evidence in the release pack, and separately review historical repository exposure; do not state that rotation is unperformed or proven solely from this register.

Open engineering/security gates include complete endpoint ownership tests, trusted proxy CIDR verification, complete DTO inventory, sensitive-read/auth-denial audit coverage, CSP review, authenticated DAST, privacy-request fulfilment, retention/deletion, backup/restore and provider/data-region evidence. Legal, tax, labour, payment and marketplace compliance still require qualified Indian professional review against actual contracts and funds flow. See [Security release checkpoint](SECURITY-RELEASE-2026-11-22.md).


**Status:** Preliminary source-backed issue register; not legal sign-off.  **Review date:** 3 November 2026.
**Scope:** KuraliUpdates marketplace (goods), seller onboarding, Daily Help, delivery partners, admin/CRM, payments/refunds, communications and hosting.
**Related standards:** Engineering Operating Standard and India Compliance, Data Governance and Product Excellence.

## 1. Executive risk assessment

KuraliUpdates should be assessed as an e-commerce marketplace, not merely a website directory. Its legal classification, contracting entity, actual fund flows and operational control must be confirmed against contracts and runtime behavior.

**Priority risks:**
1. DPDP Act/Rules phased commencement readiness: no complete data inventory, notices/purpose records, rights workflow, processor contracts, retention/deletion or breach evidence yet.
2. Consumer Protection (E-Commerce) Amendment Rules, 2026 take effect 1 January 2027. Complaint handling, NCH convergence, ranking, sponsored listings, discount history, seller disclosures and annual dark-pattern audit need implementation before then.
3. Oracle wallet/credential exposure and PR #84 remain a security/release gate. Rotate potentially exposed credentials and prove secret-only runtime configuration before merge/deployment.
4. Actual hosting/database/document/backup regions and processor access are not evidenced. Do not claim India-only storage.
5. Seller-direct payment/refund needs legal/tax review of actual fund flow, payment aggregation/custody and GST treatment. Direct transfer alone does not settle classification.
6. Social Security Code, 2020 is stated by the Labour Ministry to have been enforced on 21 November 2025 and includes gig/platform workers. Delivery and Daily Help models require Punjab-specific applicability review.

This is a source-backed issue register, not legal sign-off. Counsel, CA/CS and security specialists must validate actual entity, contracts, funds and locations.

## 2. Primary-source legal register

| Instrument | Status at 3 Nov 2026 | KuraliUpdates impact / control |
|---|---|---|
| DPDP Act 2023; G.S.R. 843(E), 13 Nov 2025 | Phased commencement: specified provisions on Gazette publication; sections 6(9) and 27(1)(d) after one year (13 Nov 2026); sections 3–5, 6(1)–(8),(10), 7–17, remaining 27, 28–34, 36–37 and 44(2) after 18 months (13 May 2027). | Map personal data and Data Fiduciary/processor roles; design purpose notices, lawful processing, consent withdrawal where applicable, rights, children safeguards, security, breach response, processor contracts, retention and erasure. The Gazette notification controls dates. |
| DPDP Rules 2025, G.S.R. 846(E), corrigendum G.S.R. 892(E) | Phased: Rules 1,2,17–21 on publication; Rule 4 after one year (13 Nov 2026); Rules 3,5–16,22,23 after 18 months (13 May 2027), subject to exact Gazette text/corrigendum. | Build rule-by-rule implementation matrix; verify exact official text and corrigendum before coding. Do not assume every rule is already in force. |
| Consumer Protection Act 2019; E-Commerce Rules 2020/2021 and 2026 amendment | Existing framework applies; 2026 amendment notified and effective 1 Jan 2027. | Legal entity/address/contact/grievance details; complaint acknowledgment within 48 hours and redressal within one month; copy of complaint; NCH convergence; truthful ranking; sponsored labels; prior 30-day lowest price; annual dark-pattern audit/certificate; specified consumer-data consent; seller/product, delivery, payment, refund/warranty disclosures; importer/country-of-origin details. Verify Gazette text. |
| Dark Patterns Guidelines 2023 | Current; 2026 amendment expressly requires yearly self-audit and visible certificate from 1 Jan 2027. | Audit checkout, consent, cancellation, bargaining, urgency/scarcity, hidden fees and refund flows; remove deceptive or obstructive patterns. |
| IT Act 2000; CERT-In directions under section 70B dated 28 Apr 2022 | Current directions; applicability/exemptions and exact operational requirements need counsel/security confirmation. | Covered entities must report specified incidents within six hours; directions include secure ICT logs for rolling 180 days within Indian jurisdiction and time synchronization. Establish incident runbook, POC, evidence preservation and provider escalation. |
| Code on Social Security 2020 | Labour Ministry letter dated 29 Jan 2026 states enforced 21 Nov 2025 and includes gig/platform workers; central/state rule and scheme-making remains relevant. | Assess aggregator duties and schemes for delivery and Daily Help; worker classification depends on actual arrangements, not labels. Review Punjab rules/schemes, registration/contributions, safety and insurance. |
| GST Act 2017 sections 9(5), 24(ix), 52 and notifications | Current; applicability depends on supply, operator role and whether consideration is collected by operator; notified services/exceptions matter. | CA must map goods, commission, platform/delivery fees, Daily Help, seller-direct transfer, TCS, registration, invoicing and reconciliation. Section 52 text links TCS to consideration collected by operator; do not infer blanket exemption from direct-pay design. |
| Food Safety and Standards Act 2006; FSS Licensing and Registration Regulations 2011 and amendments | FSSAI lists amendments dated 10 Mar and 23 Jun 2026. Section 31 requires FBO licensing/registration; category depends on actual activity. | Decide if platform itself is an e-commerce FBO, storage/warehouse/transport FBO or only marketplace. Validate applicable seller licence/registration and expiry; define traceability, recall, food complaint and handling controls. Review 2026 amendments. |
| RBI Payment Aggregator/Payment Gateway framework and PSS Act 2007 | Applies to regulated aggregation; exact marketplace boundary depends on actual funds flow and activity. | Preserve seller-direct payment only if customer pays seller and platform does not receive, pool, control or settle funds. Obtain bank/payment-partner legal confirmation. No wallet/escrow/split settlement/pooled account without approved structure. |
| Legal Metrology (Packaged Commodities) Rules 2011 and product-specific laws | Current, amended from time to time. | For applicable pre-packaged goods, collect/display mandatory declarations such as MRP, net quantity, manufacturer/packer/importer, consumer care and origin/date details as applicable. |
| Companies Act 2013 and MCA rules | Applies according to actual incorporation/status. | Confirm Kura Ventures Private Limited incorporation, registered office, directors, statutory filings, books and authority. Do not represent planned entity as incorporated without MCA evidence. |

## 3. DPDP commencement calendar

Based on Gazette G.S.R. 843(E), 13 November 2025:
- 13 Nov 2025: sections 1(2), 2, 18–26, 35, 38–43 and 44(1),(3) as specified.
- 13 Nov 2026: section 6(9) and section 27(1)(d).
- 13 May 2027: sections 3–5, 6(1)–(8),(10), 7–17, remaining 27, 28–34, 36–37 and 44(2) as specified.
- Rules have a separate phased schedule under Rule 1(2); verify G.S.R. 846(E) and corrigendum G.S.R. 892(E) for each rule.

Phased commencement is not a reason to defer secure design. Complete data mapping, notice design, purpose/consent records, processor agreements, access controls, retention/deletion, rights and breach readiness before live scale. Counsel must confirm exact obligations and later notifications.

## 4. Product and system control mapping

| Workflow | Minimum controls |
|---|---|
| Registration, OTP, sessions | Purpose notice; channel-specific verification; rate limits; secure password/session handling; no OTP/token logging; minimization; retention/deletion. |
| Seller onboarding/CRM | Explicit callback purpose/preference; distinguish service from marketing; restricted notes; access audit; document notice; retention; correction/request route. |
| Seller compliance documents | Private storage; encryption/key management; authenticated APIs; record-level access; malware quarantine; MIME/signature/size validation; download audit; expiry/replacement; retention/deletion and backup expiry. |
| Catalogue/ranking | Seller and licence details; accurate attributes; food/packaged-goods declarations; expiry/best-before where required; truthful ranking; sponsored labels; 30-day price history; prohibited goods/IP controls. |
| Cart/checkout/bargain/orders | Seller identity, total price and fees; no hidden/unrelated charges; immutable accepted-price snapshot; cancellation/refund terms; marketing consent separated; idempotency. |
| Seller-direct payment/refund | No platform custody/pooling without approved structure; show payee; bank reference/order reconciliation; refund SLA/status/evidence; written GST/payment opinion. |
| Delivery tracking | Just-in-time location; purpose and retention limit; least privilege; no indefinite history; secure transport; safety/complaint process. |
| Daily Help | Risk-based provider verification; scope/price/cancellation; worker classification; safety/grievance/incident handling; no unsupported background-check claims. |
| Admin/analytics | Strong admin auth; role separation; least privilege; record ownership; audit; masking; export/retention controls; bulk-access monitoring. |
| Security operations | CERT-In applicability decision; incident runbook; 6-hour reporting capability where covered; log retention/time sync as applicable; backups; vulnerability management; secret rotation. |

## 5. Source-audit observations and unknowns

Source baseline: main at 840842662c03ae026c9ddd996b62b074784359a0 (3 Nov 2026).

Verified source facts:
- One Spring Boot application and one Docker runtime target.
- Controllers include auth, buyer, seller, delivery, tracking, Daily Help, negotiation, admin, seller documents, seller leads, registration drafts and OTP configuration; separate E2E/diagnostics controllers exist.
- AuthController stores portal handoff tokens in process-local ConcurrentHashMap.
- AuthService accesses user/session and Seller, DeliveryAgent and DailyHelpProfessional repositories.
- OrderService directly uses Order, Seller and Product repositories plus JdbcTemplate updates to negotiation rows.
- SellerService directly uses Seller, Product, Order and BillDiscount repositories.
- DeliveryService directly uses DeliveryAgent and Order repositories plus JdbcTemplate.
- DailyHelpService centers on service/professional/booking/slot repositories.
- AdminController accesses repositories across domains and JdbcTemplate.
- SecurityConfig previously inspected: /admin/** requires ADMIN; /buyers/**, /sellers/**, /delivery/** and catch-all are permitAll and rely on session filter/service checks. Full endpoint-by-endpoint tests remain incomplete.
- Migrations visible: Java V14–V22 and SQL V22_1–V30. Source files do not prove execution against Oracle.
- Seller documents use Oracle BLOB/private API source; end-to-end authorization, encryption/key custody, retention/deletion remain unverified.
- Tracked Oracle wallet ZIP and Dockerfile wallet copy were observed; PR #84 requires replacement secrets/configuration validation before merge/deploy. Treat credentials as potentially exposed and rotate.

Not evidenced:
- Render backend region verified Singapore on 3 Nov 2026; frontend static site is CDN-served and no single region is exposed in service details. Oracle database/replicas/backups, logs, email/SMS, document storage and other vendor regions; processors/subprocessors and support access remain unverified. India is the production target, not current backend residency.
- Complete data inventory, lawful purposes/notices/consent, retention/deletion/backup expiry and data-principal request process.
- Live Oracle schema, applied Flyway versions, FK/trigger metadata and restore test.
- Full endpoint authz/record-owner tests; all repository writers, native SQL and transaction participants.
- Scheduler/async/event/WebSocket/external integration inventory and all workflow retry/failure traces.
- Actual incorporation, seller contracts, grievance officer, local licences, FSSAI role, GST position and bank/payment-provider confirmation.
- Punjab-specific labour/scheme, Shops and Establishments, local trade and municipal requirements.

## 6. Hosting region evidence (3 November 2026)\n\nRead-only Render service inspection verified:\n- Backend web service `kuraliupdates-bazaar` (`srv-db0fv9egekts739hfa6g`): `region=singapore`. Current backend is therefore outside India.\n- Frontend static site `kuraliupdates-frontend` (`srv-db5m757lot8c73fer22g`): static-site service; service details expose no single deployment region and it is served through a CDN. Confirm provider cache locations and ensure static bundles contain no user-specific/personal data.\n- Oracle database, replicas, backups, object/document storage, logs, CDN cache behavior, email/SMS providers, support access and disaster recovery: not verified.\n\nThe inspected Render service region choices did not include India. Do not assume Render can be switched in place to an Indian region. Select an India-capable production compute/database/storage provider or architecture, then verify every data flow and contractual/subprocessor term before launch. No hosting setting was changed.\n\n## 7. Priority remediation

| Priority | Action | Closure evidence |
|---|---|---|
| P0 | Rotate exposed Oracle credentials/wallet; validate secret-only runtime; review PR #84 safely. | Rotation evidence, secret inventory, image/source scan, startup proof and approved rollout. |
| P0 | Data inventory, data-flow and provider-region/processor register. | Field/table/object map; provider contracts/configuration; region, subprocessors, backups and access. |
| P0 | Complete endpoint authorization and record ownership matrix. | Automated anonymous/wrong-role/wrong-owner/admin/revoked-session tests. |
| P0 | 2027 e-commerce amendment readiness. | Complaint/NCH process, ranking/sponsored labels, 30-day price history, dark-pattern audit, seller disclosure checklist. |
| P0 | Confirm legal entity, disclosures, grievance officer and seller agreement. | MCA evidence, published disclosures, signed versioned agreement and escalation SOP. |
| P0 | Payment-flow and GST opinion. | Customer-to-seller fund diagram, platform fee/commission/delivery/refunds and written tax treatment. |
| P1 | DPDP control plan to 13 Nov 2026 and 13 May 2027. | Rule-by-rule matrix, notices, purpose records, rights, retention/deletion, processor contracts, breach runbook. |
| P1 | Seller document lifecycle and food applicability. | Licence validation, private document tests, malware quarantine, access audit, expiry/retention/deletion. |
| P1 | Gig/platform worker and Punjab review. | State rules/scheme analysis, worker model, contributions/registration decision, safety/insurance SOP. |
| P1 | Product listing controls. | Category restrictions, Legal Metrology attributes, FSSAI validation, origin/importer fields. |
| P1 | CERT-In operational controls. | Applicability decision, POC, log/time sync, incident simulation and provider escalation. |
| P2 | Domain boundaries and frontend dependency map. | Module tests, API contracts, import boundaries, route/context consumer maps. |

## 8. Official sources reviewed

- Gazette G.S.R. 843(E), DPDP commencement: https://egazette.gov.in/WriteReadData/2025/267647.pdf
- MeitY DPDP Rules and timeline library: https://www.meity.gov.in/documents/act-and-policies/digital-personal-data-protection-rules-2025-gDOxUjMtQWa
- PIB Consumer Protection (E-Commerce) Amendment Rules 2026, 10 Sep 2026: https://www.pib.gov.in/PressReleasePage.aspx?PRID=2308759
- Department of Consumer Affairs rules and dark-pattern guidance: https://consumeraffairs.gov.in/pages/consumer-protection-acts
- CERT-In directions: https://www.cert-in.org.in/Directions70B.jsp
- Labour Ministry letter on Social Security Code, 29 Jan 2026: https://www.labour.gov.in/static/uploads/2026/03/d70bb9f7e87ec48bd64fde40329f9c09.pdf
- CBIC GST Act section 52: https://taxinformation.cbic.gov.in/content-page/explore-act/1000325/1000001
- FSSAI licensing/registration: https://www.fssai.gov.in/business/licensing and https://www.fssai.gov.in/business/registration
- FSSAI licensing/registration amendments 2026: https://www.fssai.gov.in/food-law/regulations/amendments/licensing-registration
- RBI: https://www.rbi.org.in/

## 9. Phase 0 exit criteria — not met

Phase 0 is complete only when every endpoint has method/path/authz/record-owner classification and tests; every table/entity/repository/native SQL writer/transaction/migration has an owner; scheduler/async/event/WebSocket/integrations are inventoried; critical journeys include failure/retry/security/privacy/financial traces; frontend route/build/hosting/import/context/session dependencies are mapped; hosting/data residency/processors/secrets/backups/retention/deletion are evidenced; legal applicability is reviewed by qualified professionals; and Critical/High risks have containment and accountable owners.

**Phase 0 remains open.** This register improves legal discovery but does not close technical, provider, schema, runtime or legal-professional gates. Do not begin broad package moves, production rollout or live seller onboarding while blockers remain unresolved.


---

## Source: `WEB-SECURITY-HARDENING-STATUS.md`

# Web security hardening — PR #382 status

Scope: web application and Spring Boot API only. Native iOS is explicitly excluded.

## Implemented on this branch

- **Same-origin API proxy:** Vercel rewrites `/api/v1/*` to the Render API before the SPA fallback. Production and development browser code use `/api/v1`; Vite proxies that path to `http://localhost:8080` (or `VITE_DEV_API_PROXY_TARGET`) locally. `mountPortal` installs the same secure fetch transport for every standalone role portal, not just the combined root app.
- **Cookie authentication:** the browser receives a `__Host-ku_session` cookie with Secure, HttpOnly, SameSite=Lax and Path=/ attributes after OTP verification, portal handoff redemption, and legacy bearer-session validation. Logout revokes the server session and clears the cookie. Cookie sessions take precedence over Authorization headers at the filter boundary so existing controller/service contracts remain compatible.
- **CSRF:** same-origin browser mutations require an allowlisted Origin plus a constant-time double-submit `__Host-ku_csrf` / `X-KU-CSRF` match. The browser transport bootstraps the CSRF cookie before unsafe API calls. Non-browser bearer integrations without cookies remain compatible.
- **Browser token storage:** successful OTP and legacy-session bootstrap replaces the stored bearer value with a non-secret marker. The shared fetch transport removes Authorization headers after cookie upgrade. Legacy raw bearer values are accepted only for the first session restoration request so existing users can be upgraded without a forced logout.
- **Session token hashing:** application-issued session tokens are SHA-256 hashed before persistence. AuthService lookups, active-role lookups, logout, delivery tracking and portal handoff use the same digest. Portal handoff rows store the source session digest, not the raw credential.
- **Oracle migration:** V43 converts existing `USER_SESSIONS.SESSION_TOKEN` and `AUTH_PORTAL_HANDOFFS.SESSION_TOKEN` values to lowercase SHA-256 hex in place, preserving valid existing browser tokens because lookups hash the presented token before querying. Migration has not been run against staging or production from this session.
- **Session lifetime:** first-party browser sessions use a 30-minute sliding idle expiry and 12-hour absolute expiry. Browser transport rotates the opaque token every 15 minutes of active API use; in-tab single-flight and cross-tab Web Locks/localStorage coordination reduce races, and Oracle compare-and-update rejects concurrent/replayed rotation. Non-browser bearer clients retain their 12-hour absolute expiry. Portal handoff sessions cannot outlive their source.
- **Security headers:** HSTS, no-store cache controls, strict referrer policy, CSP report-only and Permissions-Policy are configured. CSP remains report-only pending a real asset/report review.
- **Automation and dependency remediation:** CodeQL covers Java and JavaScript/TypeScript. Trivy scans Maven and Bun dependency manifests/lockfiles without relying on GitHub Dependency Graph. Its first scan identified a high-severity Vite advisory; Vite and the Bun lockfile were upgraded from 8.3.2 to patched 8.3.3. On commit `74357f0`, CodeQL, Trivy and the backend Docker security gate passed. The ZAP baseline ran against the configured HTTPS `STAGING_BASE_URL`: 57 passive checks passed, 11 warnings were reported, and no new failures were reported. The action is configured `fail_action: false`, so a successful job is not a clean-scan certification.
- **OTP abuse throttling:** OTP send is limited to 5 requests per identifier per hour; OTP verification is limited to 20 per identifier per hour, in addition to the existing cooldown and five-attempt OTP consumption rules. The browser transport adds a random UUIDv4 device key; device limits are 10 sends and 30 verifications per hour. Device keys are treated as untrusted abuse-friction signals, and only their SHA-256-derived rate-limit bucket is persisted.
- **Trusted client IP handling:** `TrustedClientIpResolver` ignores forwarded headers unless the immediate peer is in the explicitly configured `ku.security.trusted-proxy-cidrs` CIDR list. When configured, it walks the forwarding chain from the trusted edge inward and selects the first untrusted hop. Until the actual Render ingress/Vercel proxy chain is verified and `KU_SECURITY_TRUSTED_PROXY_CIDRS` is configured, IP-based OTP buckets are intentionally not activated; arbitrary `X-Forwarded-For` is never trusted.
- **Session lifecycle:** V46 adds an immutable absolute expiry. Browser sessions have a 30-minute sliding idle expiry and a 12-hour absolute lifetime. The browser performs single-flight opaque-token rotation every 15 minutes of active API use; Oracle compare-and-update prevents concurrent/replayed refreshes from rotating the same token twice. Existing active sessions receive up to 30 minutes after migration before needing a fresh login.
- **Admin MFA:** admin API access now requires TOTP step-up after the ADMIN role check. TOTP secrets are AES-GCM encrypted with a domain-separated key derived from the existing `JWT_SECRET`; 10 one-time recovery codes are stored as hashes; the step-up cookie is HttpOnly, Secure, host-only and expires after 10 minutes. Step-up is bound to the active session digest, and a database counter prevents TOTP replay. The admin portal includes setup, confirmation, recovery-code display and challenge screens. Do not rotate `JWT_SECRET` without a planned admin MFA re-enrollment/key-rotation procedure.
- **Admin mutation audit:** V44 adds an append-only `SECURITY_AUDIT_EVENTS` table. A web interceptor records successful and failed admin mutations with actor, action, target, HTTP status and redacted handler metadata; request bodies and credentials are never stored. Failed mutation/audit-write conditions are also emitted as structured application logs. External alert routing is not configured here.
- **Admin response DTOs:** seller and delivery-fleet list/detail mutation responses now use explicit admin DTOs. Internal seller agreement IP and E2E run metadata are excluded from the response contract.
- **Regression tests:** added cookie-session filter tests, CSRF allow/deny tests, token-hash tests, portal handoff digest assertions, trusted-proxy spoofing tests, OTP device/IP limiter tests, TOTP/recovery/replay tests, admin audit/DTO tests and Vercel/Vite same-origin proxy contract tests. Browser local login/handoff tests were updated to use cookies. The registration flow was corrected to accept first-party cookie login responses that intentionally omit a JavaScript bearer token.

## Remaining controls before security programme completion

1. **Trusted-proxy IP activation:** identifier and device OTP limits are implemented. The IP limiter is implemented but deliberately inactive until the actual Vercel-to-Render immediate-peer chain is verified and `KU_SECURITY_TRUSTED_PROXY_CIDRS` is configured with exact CIDRs. Do not use `0.0.0.0/0`, guess ranges, or trust arbitrary forwarded headers.
2. **Complete IDOR/ownership matrix:** inventory every protected read/write across buyer, seller, delivery, Daily Help, documents, negotiations, tracking and admin; add owner-positive and wrong-owner/wrong-role negative tests for every endpoint. Existing route-role gates and selected ownership tests are not a complete audit.
3. **Admin MFA operations:** TOTP enrollment, session-bound 10-minute step-up, recovery codes and replay prevention are implemented. Before enabling in the deployed environment, rehearse V45 on isolated staging Oracle and verify the admin authenticator enrollment/recovery journey. A lost-authenticator-and-lost-recovery-codes break-glass procedure must be documented and access-controlled.
4. **Idle timeout and refresh rotation:** implementation and automated regression coverage exist (30-minute idle expiry, 12-hour absolute expiry, 15-minute active rotation and compare-and-update replay protection). Still required: rehearse the complete lifecycle on staging Oracle, including idle expiry, absolute expiry, cross-tab refresh, concurrent refresh and replay rejection.
5. **Explicit DTO inventory:** seller and delivery-fleet admin responses now use explicit DTOs. Continue the endpoint-wide audit and convert remaining entity responses, especially across admin, buyer, seller, delivery and Daily Help, without breaking portal contracts.
6. **Audit and alerts:** admin mutations now have append-only database audit events and structured failure logs. Extend coverage to sensitive admin reads, auth/session events and resource-denial events; define retention, access review and external alert routing. Never log bearer tokens, OTPs or document contents.
7. **CSP enforcement:** review real browser reports and third-party asset requirements, then remove unsafe directives and enforce CSP in a separately validated step.
8. **Authenticated DAST:** unauthenticated ZAP baseline completed on the configured staging target with 57 passes, 11 warnings and zero new failures. Triage the 11 warnings and run authenticated DAST with dedicated non-production identities; the baseline scan is not authenticated and is not a substitute.
9. **Operational validation:** verify Vercel rewrite, 30-minute idle refresh, absolute expiry and cookie behavior on every deployed portal hostname; configure and verify trusted proxy CIDRs; rehearse V43–V46 on isolated staging Oracle; complete all web role journeys and inspect CI on the final PR head before merge.

## Safety and deployment boundary

- No iOS source or build configuration changed.
- No production deployment, Vercel project environment variable, Render configuration, secret, or live database was changed from this session.
- V43 (session-token hashing), V44 (admin security audit), V45 (admin TOTP MFA) and V46 (idle/absolute session expiry) are committed but have not been executed against Oracle. Do not merge/deploy until staging migration rehearsal, backup/rollback, refresh-concurrency and admin MFA recovery checks pass.
- Keep PR #382 in draft until remaining critical controls and final-head tests pass.

## Latest staging scan follow-up — 22 November 2026

- ZAP baseline workflow runs `45006165801` and `45006900774` completed against the configured `STAGING_BASE_URL` secret. The target value is masked in GitHub logs. Both scans covered 3 URLs and reported 57 PASS, 11 WARN-NEW, 0 FAIL-NEW and 0 FAIL-INPROG. The job passed because `fail_action: false`; warnings remain open for triage. The second scan ran before this PR's Vercel header changes were deployed to the staging target, so it does not validate those new edge headers.
- The 11 warning categories were: cache-control directives, anti-clickjacking header, X-Content-Type-Options, CSP enforcement header (the application intentionally currently uses report-only), storable redirects for robots/sitemap, retrieved-from-cache, Permissions Policy, cross-domain misconfiguration, modern web application fingerprint, missing SRI, and COEP.
- Added Vercel edge headers for HSTS, X-Content-Type-Options, X-Frame-Options, Referrer-Policy, Permissions-Policy, X-Permitted-Cross-Domain-Policies and CSP report-only. Added no-store to `/` and `/index.html`, leaving hashed static asset caching unaffected. Added a frontend contract test for these headers. The frontend check passed on the latest branch head; the staging site has not yet been deployed with these changes.
- Do not claim the 11 ZAP warnings are resolved until the edge-header changes are deployed to staging and a subsequent scan verifies the result. Some findings (CSP enforcement, SRI, COEP, cross-domain policy and modern-app fingerprint) require deliberate compatibility/risk review rather than blindly adding headers.
