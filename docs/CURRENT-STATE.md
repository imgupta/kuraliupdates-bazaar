# Current product and engineering state

**Source baseline:** `main` at `54f1759003ffefe81627e7da8193e73dbf3d4d7c` (6 December 2026).  
**Evidence rule:** This page summarizes source and merged implementation. It does not certify live provider configuration, Oracle schema state, deployment health, legal compliance or production readiness.

## Product and portals

KuraliUpdates provides two customer journeys:

- **Online Shop:** local product discovery, seller comparison, bargaining where enabled, seller-grouped checkout, seller-direct payment recording, order tracking, issues and returns.
- **Daily Help:** service discovery, professional availability, booking and start/completion lifecycle.

The web application provides Buyer, Seller, Delivery, Daily Help Professional and Admin role experiences. These are role portals within a shared React application/runtime, not five independently deployed backend services.

## Runtime architecture

- Frontend: React 19, TypeScript, Vite and Tailwind.
- Web hosting: Vercel static web builds, including role-specific portal builds.
- API: one Dockerized Java/Spring Boot modular monolith on Render.
- Persistence: Oracle Autonomous Database.
- Schema evolution: Flyway SQL and Java migrations; Hibernate DDL generation remains disabled.
- Browser request path: Vercel same-origin `/api/v1` rewrite to the Render API unless an explicitly configured API base URL is used.
- The owner-designated hosted environment is shared staging. Do not infer a separate production environment from a custom domain or provider label.

## Current functional areas

### Buyer
Product discovery and search, seller comparison, negotiation, cart and multi-seller checkout, order history/tracking, payment status/reference, issue reporting, returns and Daily Help booking. Buyer grouped-order presentation preserves seller suborders and keeps Store Pickup orders independent.

### Seller
Registration and onboarding, admin-reviewed applications/documents, store/catalogue/inventory, purchase-invoice OCR with seller confirmation, orders and fulfilment, buyer issues/complaints, returns, seller payment/refund evidence, commercial terms, billing and statements.

### Delivery
Agent profile/availability, available jobs, claim, seller pickup confirmation, buyer handover OTP, location/tracking and eligible return pickup. Delivery supports persisted rider routes with compatible independent buyer orders and seller pickup stops. Rider-level locking serializes claim/pickup/completion/OTP resend operations. Returns remain a separate workflow and are not forward-delivery route stops.

### Daily Help
Professional registration/profile, verification, availability/slots, job/booking status, start and completion OTP, authorized override and earnings/dashboard.

### Admin
Seller CRM/onboarding and document review, seller/delivery/professional operations, order and return administration, complaints/policies, financial reconciliation/reporting, commercial/tax configuration review, privacy/compliance and security diagnostics.

See [Portal-wise functional reference](PORTAL-FUNCTIONAL-REFERENCE.md) and [All flows end-to-end](ALL-FLOWS-END-TO-END.md) for detailed role journeys.

## Integrations and configuration dependencies

- Resend: email OTP and delivery handover email.
- MSG91: SMS OTP when configured.
- Google Cloud Vision: optional seller invoice OCR; manual review remains available.
- ClamAV: seller document/invoice malware scanning; scanner failure is fail-closed.
- Maps: OpenStreetMap fallback; Google Routes road-routing features require valid configuration.

Source presence does not prove provider credentials, network access, sender verification or successful delivery.

## Financial and payment boundaries

- Grocery product payments are buyer-to-seller direct; KU does not collect, escrow or settle product funds.
- Seller commission, platform charges, buyer fees, delivery classification and applicable tax components are represented separately in financial configuration/snapshots and seller billing records.
- Financial rules are draft/review/approval controlled; approval alone does not activate a rule.
- Historical order financial snapshots are immutable; corrections use linked adjustment/reversal/credit records.
- Seller billing documents are commercial statements where tax is NOT_ASSESSED; do not describe them as statutory GST invoices.
- Seller-recorded refund evidence does not independently prove external settlement.
- Outbox PENDING does not prove email delivery.

See [Financial and order commerce](FINANCIAL-AND-ORDER-COMMERCE.md).

## Engineering and schema cleanup status

The recent clean-start work has delivered the following source changes:

- PRs #490 and #491: configurable delivery route foundation, persisted route/order/stop projection, route compatibility checks and typed delivery route contract.
- PR #498: rider-row locking for OTP resend, repository-backed available-job projection, typed delivery order mapping and explicit delivery API errors; return pickup remains separate.
- PR #497: stable authenticated user ID is required for role-profile resolution; contact fallback is limited to unlinked legacy profiles.
- PRs #494–#496: frontend runtime consumers migrated to domain APIs, legacy API facade retired, and order DTO compatibility guarded.
- PR #499: schema-ownership audit guard checks migration/versioning and profile-specific Flyway/Hibernate settings; seller commercial terms and billing source-of-truth documentation reconciled.

These changes do not complete the full clean-start project. Remaining work includes migration-to-JPA/JDBC/native SQL reconciliation, Oracle object parity, role-profile linkage evidence, remaining catalogue/order compatibility consumers, and an isolated disposable-Oracle clean-schema rehearsal.

**Flyway remains the schema migration authority.** Do not remove Flyway, enable Hibernate create/update, reset shared staging, or delete compatibility/data paths without the documented evidence and separately approved isolated rehearsal. No live Oracle dictionary/data query or schema reset is evidenced by the current source baseline.

The cross-domain audit and its evidence limits are in [Workstream 0 audit](CLEAN-START-WORKSTREAM-0-AUDIT.md), [backend lifecycle/schema audit](CLEAN-START-BACKEND-LIFECYCLE-AND-SCHEMA-AUDIT.md), [frontend API dependency/DTO matrix](CLEAN-START-FRONTEND-DEPENDENCY-MATRIX.md), and [clean-start plan](CLEAN-START-SIMPLIFICATION-PLAN.md).

## Buyer/Seller UI implementation status

The six planned UI workstreams are merged: shared UI foundation (#476), multi-order correctness/OTP boundary (#477), Buyer discovery/checkout and account/order presentation (#480), and Seller workspace extraction/lazy loading/recovery (#485). Automated CI evidence is recorded in the relevant merged PRs. Manual authenticated role walkthroughs, responsive visual review and assistive-technology review remain release sign-off tasks; do not infer their completion from CI.

## Canonical references

- [Architecture](../ARCHITECTURE.md) · [Deployment](../DEPLOYMENT.md)
- [Portal-wise functional reference](PORTAL-FUNCTIONAL-REFERENCE.md) · [All flows](ALL-FLOWS-END-TO-END.md)
- [Buyer and Daily Help](BUYER-AND-DAILY-HELP.md) · [Seller operations](SELLER-OPERATIONS.md)
- [Financial and order commerce](FINANCIAL-AND-ORDER-COMMERCE.md) · [API](API.md) · [Database](DATABASE.md)
- [Security and compliance](SECURITY-AND-COMPLIANCE.md) · [Testing and release](TESTING-AND-RELEASE.md)
- [Workstream 0 audit](CLEAN-START-WORKSTREAM-0-AUDIT.md) · [Frontend API dependency matrix](CLEAN-START-FRONTEND-DEPENDENCY-MATRIX.md)

## Evidence limitations

This repository snapshot cannot establish the currently applied Oracle migration version, live database object parity, actual provider delivery, deployed runtime health, production data residency, complete dynamic/external SQL writers, or legal/tax approval. Record those only with current environment-specific evidence.


## Documentation/source reconciliation status — 6 December 2026

The canonical technical references are being reconciled against source baseline `54f1759003ffefe81627e7da8193e73dbf3d4d7c`. The repository tree at that baseline contains 40 production controller classes, 49 production DTO source files plus 2 DTO test files, 22 JPA entity source files, 59 Flyway migration source files and 18 domain API client modules (plus shared transport/configuration). These counts are file inventories, not proof of runtime behavior or schema application.

### Implemented source areas

- Identity/session: OTP login/registration, role discovery, profile/address management, session refresh/logout, portal handoff, rate limiting and admin MFA.
- Buyer commerce: product search, seller comparison, negotiation, single-seller order and multi-seller checkout, order history/cancellation, seller-direct payment references, buyer issues, item adjustments and return requests.
- Seller operations: registration lead/draft/application, document upload/scan/review, catalogue/inventory/discounts, purchase-invoice OCR/manual review, order fulfilment, unavailable-item adjustment/refund evidence, complaints, payment destination, returns, commercial terms and billing.
- Delivery: agent profile/availability, available and assigned jobs, single-order and checkout-group claim, persisted route header/order/stop records, pickup, handover OTP and tracking. Return pickup is a separate flow.
- Daily Help: service catalogue, availability/slots, booking, professional acceptance, start OTP, completion OTP/authorized override and earnings projection.
- Admin: account and seller operations, application CRM, document review, orders/refunds/notes, COD/payment review, complaint policy, financial configuration/reconciliation/reports, billing, privacy/compliance, MFA and diagnostics.
- E2E infrastructure: run-scoped auth, fixtures, OTP capture/readiness and cleanup endpoints. These are not product endpoints.

### Known limitations and explicit non-claims

- This is a source audit. No live Oracle dictionary, `flyway_schema_history`, production data, backup/restore or clean-schema Oracle rehearsal was queried or changed.
- No statement here proves that a third-party provider delivered an email/SMS, that ClamAV was reachable, OCR was accurate, a refund settled externally or an outbox notice was delivered.
- Current seller billing PDF is a commercial statement with tax NOT_ASSESSED, not a statutory GST tax invoice. Draft/approved financial configuration is not automatically active or CA/legal-approved.
- Grocery buyer product funds are seller-direct; KU is not represented as product-fund custodian or escrow.
- Shared staging is the owner-designated hosted environment. A separate production environment, India residency, production backup policy and live deployment SHA require provider/account evidence.
- Frontend route guards and UI visibility are not authorization. Controller, service and data ownership checks remain the security boundary.
- Compatibility mappers and legacy financial/identity fallbacks remain until all consumers and legacy records are proven safe to remove.

## Engineering tracker — 30 December 2026 stabilization

Branch `feature/platform-fee-activation`, [PR #527](https://github.com/imgupta/kuraliupdates-bazaar/pull/527) against main `3772bde4`. Evidence below starts at `6a19f0b8`. Use the PR head and [checks](https://github.com/imgupta/kuraliupdates-bazaar/pull/527/checks) for the candidate containing this entry. No candidate deployment, live fee activation or Oracle migration is certified.

| ID | Priority and status | Objective and dependency | Evidence, acceptance and next action |
| --- | --- | --- | --- |
| ST-01 | P0 Blocked | Restore staging database reliability on main | [Run 52723896562](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/52723896562) passed backend/frontend but browser buyer token requests timed out. Render free Singapore reported ORA-18730, ORA-17902, ORA-12523 and Hikari invalidations through 10:04 UTC. No evidence of capacity exhaustion. Verify Oracle listener and readiness before controlled staging validation. No TLS or retry changes. Vercel skipped six unaffected builds on main via ignored-build rules. |
| ST-02 | P1 Validation in progress | Restore cookie registration on #527 | Buyer and seller OTP success accepts a user without JSON token, including seller resume. Local contract tests passed. Verify new buyer, seller draft, uploads and resume against isolated staging after ST-01. |
| ST-03 | P0 Blocked | Prevent undisclosed charges and preserve financial evidence on #527 | Quoted FIXED_PER_ORDER, stale quote rollback, audited activation, pickup routing and child-order discounts. Confirm charge unit for multi-store checkout and supplier/tax, cancellation and seller remittance treatment before enabling. Validate V79 on isolated Oracle with recovery point and check COD/UPI, refunds and ledger reconciliation. See FINANCIAL-AND-ORDER-COMMERCE.md. |
| ST-04 | P1 Blocked | Fresh schema bootstrap on #524 | Separate PR edits V1. Verify applied migration history, checksums and relevance of prior V14 recovery notes before disposition. Main includes V49 retry fix #525. No historical migration changed here. |
| ST-05 | P0 Validation in progress | Protect seller-service-area PUT on #528 | Independent MFA change at 3b30712d. Check current PR status, authorization tests and staging separately. |
| ST-06 | P2 Pending | Resume cleanup and delivery status synchronization | C1 #505, C2 #518 and C3 #519 merged. Reconcile C4 against CLEANUP-DELETION-REGISTER.md and C2-API-CONTRACT-CLEANUP.md. Verify stale delivery status refresh and ownership before removing paths. |
| ST-07 | P1 In progress | Reconcile regression suite | 358/363 local passes on the follow-up to a4f7c91c. See ST-07 evidence below for remaining portal checks and release gates. |

Local candidate evidence: JDK 25 Maven verify with CI placeholders, explicit Mockito agent and H2 (958 tests passed before admin capability wording update). TypeScript, Vite, cleanup inventory, static inventory, audit, complexity and 15 focused frontend tests passed. Local Playwright login/admin flows passed 12/12 using temporary Chromium configuration. Schema source audit found 69 migrations through V79. None of these substitute for isolated Oracle or staging tests. Recheck current candidate CI, independent reviews and rollout evidence before merge.

Review findings for ST-02 and ST-03: first seller upload now takes the returned application credentials directly, avoiding stale state. Refreshing only the fee preserves the pending checkout storage key. Activation defaults off pending seller ledger and refund attribution, isolated V79 testing, and evidence of a matching full server delivery quote (Buy Now still uses local delivery pricing). Independent reviews hold merge. Final validation and exact candidate SHA belong in the linked PR.

Additional local evidence: 16 focused frontend tests passed after direct seller upload handoff and checkout retry coverage. The checkout modal reads pickup availability from server configuration. Three local Playwright component checks used a temporary Vite harness with synthetic context and API responses to verify pickup amounts and submission for one seller with a fee, two sellers with fees, and one seller without a fee. These do not validate Oracle or live checkout. The 24 baseline failures remain tracked separately.

### Engineering tracker update — 30 December 2026, after candidate CI

- ST-01 (P0 blocked) — [preflight](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/52731494195) passed liveness but BUYER session issuance returned 404 and run-scoped cleanup 500. [Browser job](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/52731494365/job/163201899188) reproduced both statuses, with 3 passed, 2 failed, 7 skipped. Render Oracle timeouts reported through 10:28 UTC. The HTTP statuses alone do not prove a single cause. Check protected staging configuration, synthetic identity presence, DB connectivity and cleanup logs before retry. Owner requested a read-only OCI check.
- ST-02/ST-03 (validation blocked) — local JDK 25 Maven verify passed 959/959, focused frontend 16/16. Full Node sweep 336 passed, 24 baseline failures. Frontend, backend, [Docker](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/52731494338) and [security](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/52731494085) checks passed at a2170d38. No deployment or live fee activation.
- ST-05 (P0 validation in progress) — #528 e14f749 fail-closed admin MFA, 48 focused local backend tests passed, standard CI canceled at last independent handoff, unmerged.
- ST-06 (P2 pending) — C4 main audit found 68 migrations and 100 unique application table owners matching 100 historical entries. Independent unpublished patch removes three obsolete non-Flyway scripts with a source guard, 4/4 audit tests passed. Coordinate separately. Candidate V79 is additional.
- ST-08 (P2 validation in progress) — #529 d437550 shared UI tokens and accessible dialogs, forms and feedback. Six local builds and five Chromium checks passed, CI pending at independent handoff. Keep separate from fee work.

### PR #527 follow-up to a2170d38 — validation blocked

- ST-01. Render is manually suspended and Oracle recovery unverified. Earlier cleanup 500s coincided with ORA-18730 on the cleanup mutex query. Buyer 404 remains unresolved between staging allowlist and synthetic identity. Server diagnostics now distinguish the cases without logging identities. No manual staging rerun.
- ST-03. Buyer checkout and Buy Now use POST /buyers/orders/quote and compare final order amounts before commit. Nonzero multi-store fees fail closed until the charging unit is approved. Activation defaults off. V80 records confirmed refunds against immutable snapshots. V81 separates buyer fees from delivery refunds. Seller-direct remittance uses existing invoice collection and credits.
- Functional review found price and quote inconsistencies. Shared catalog pricing and full quote checks added. Finance review identified historical fee overlap and reversal risks. New snapshots separate buyer collection and tests cover unbilled and billed reversal. Independent Oracle review and release approval still outstanding.
- Local JDK 25 Maven clean verify passed 970 tests with synthetic settings. Scheduled tasks logged missing tables in empty H2 contexts. TypeScript and Vite passed. Node/tsx passed 341 of 362 with 21 pre-existing failures still tracked under ST-07. A temporary synthetic Chromium harness passed three Buy Now scenarios covering delivery, pickup and invalid quote. Source audits reconcile 291 operations and 71 migrations. No live workflow or Oracle validation inferred.
- Next verify V79–V81 and recovery on an isolated Oracle copy, exercise concurrent billing and reversals, resolve the outstanding fee policy, and inspect required checks after infrastructure recovery. Do not merge, deploy or activate while blocked.

### ST-07 · PR #527 follow-up to eedccd18 · validation in progress

- Quote and placement now cap each rounded delivery share at the remainder. Four equal sellers sharing ₹0.02 previously risked a negative last charge. Buyer validation rejects duplicate lines, invalid paise, incomplete totals, unexpected pickup delivery and unapproved multi-store fees. Activation stays off.
- Buyer refund requests and seller initiation lock the owned order before payment. Unavailable-item adjustments lock the order before seller-wide replay checks. Mockito verifies SQL order and changed payment links. Oracle concurrency and V79 remain unverified.
- Local JDK 25 Maven verify passed 973 tests with synthetic configuration. TypeScript and Vite passed. Node/tsx passed 351/363 versus 341/362 on eedccd18 and 329/353 on main 3772bde4. Updated billing, reconciliation and grouped-order checks against current service boundaries and sorting.
- Still failing outside this financial change are six seller operations/returns checks, five buyer UI/Buy Again checks and one cart layout check. Review separate portal fixes before merging. Require exact-head CI, isolated Oracle validation, staging recovery and a multi-store fee decision before release. Render remains manually suspended.

### ST-07 · #527 follow-up to a4f7c91c · validation in progress

- Restored vertical coupon input padding while retaining the 44px minimum height and shrink behavior. No price, calculation, API, fee activation or migration changes.
- Six seller checks now follow the overview fallback and action callbacks, order workspace search and filter bindings, remaining return quantity after unavailable and returned items, V52 creation and V53 default, root-admin delegation and audit event, and product override validation in ReturnPolicyService.
- Local TypeScript, combined Vite and five portal builds passed. Focused cart layout and seller checks passed 16/16. Full Node/tsx suite passed 358/363 (previously 351/363). Five unchanged buyer source checks still fail on the shared Buy Again Button, three shared UI import paths and the typed useDialogFocus call. Source review alone does not establish runtime accessibility.
- Before release, verify exact-head CI, independent reviews and staging. Keep fees off. If #530 lands, V80 BUYER_FEE_REFUNDS needs separate ownership review and declaration before the combined audit can pass. No approval is implied.

### ST-08 · Split admin refunds · Local validation only
On #527 base f181fce0, processing ₹99.99 then ₹0.01 on a ₹100 order missed buyer fee reversal. Request and processing now lock the order before reading it and reconcile only processed admin amounts for that order. Full cumulative repayment triggers the existing seller ledger reversal. No partial fee policy or subscription/commission change.
Direct JDK 25/JUnit with synthetic H2 and mocked ledger boundary reproduced the missing call. SplitRefundTest and BuyerFeeRemittanceTest passed 5/5 after correction, including ledger failure rollback and duplicate rejection. No full Maven or Oracle validation for this patch.
Before release verify Oracle contention across refund, adjustment, cancellation and billing, isolated V79/V80 and forward ownership review. Keep activation disabled and positive multi-store fees blocked pending the charging-unit decision. Verify lost-response recovery separately. Identical placement retries look up the prior result before pricing, while a changed quote with the same key conflicts because the server hashes the full request. A changed payload can change the browser key. Verify order history before resubmission. Staging remains suspended.

ST-08 review follow-up (local only). The original eight controller and four remittance tests passed on f181fce0, while the new split test failed. On da649f3d three controller fixtures lacked the processed sum. Added exact order-lock and aggregate stubs, retained all assertions, moved reconciliation checks ahead of ledger effects and ordered full fee reversal before commission. Direct JDK 25/JUnit passed 15/15 including concurrent distinct H2 transactions, rollback, controller lock sequence and missing, excessive or inconsistent sums. Controller calls use synthetic authenticated context, not HTTP. H2 uses a mocked ledger seam and cannot establish Oracle lock behavior.

Lock review: admin takes order then refund row, full reversal locks seller before commission. Positive buyer fee accrual takes seller before commission insert. Adjustment creation takes order then seller, confirmation takes batch and reverses explicit fee before commission. Direct refund confirmation takes order then payment then seller on full reversal. Billing takes seller before invoice. Commission-only paths need not take a seller lock. Verify combined races on isolated Oracle.
Release risks: BUYER_FEE_V1 exits before legacy seller fee rules. Older snapshots retain historical terms, but absent snapshots can still accrue a seller fee from rules effective at the event date. Verify provenance and eligibility before release, preserving posted history. Per-refund rounding can under-reverse commission (₹1 commission on ₹3 basis split three ways returns ₹0.99). Check cumulative basis and residual attribution including prior adjustments before changing allocation.

### ST-09 · P0 · Commission rounding blocked on historical attribution
Local JDK 25 and H2 Oracle mode, real SellerCommercialLedgerService at 4938dae8. Seven existing tests and the over-refund cap passed. Three additional probes failed. For ₹1 on ₹3 basis, A/A/B/C refunds of ₹1 produced three unique entries but left ₹0.01 outstanding, also with concurrent transactions. Two ₹0.01 refunds produced no credit despite a ₹0.01 cumulative proportional result. After the first, every ledger field matched the no-refund state. This is synthetic evidence only.

V54 records basis and signed amount. V55 permits multiple reversals with unique (REFERENCE_ID, ENTRY_TYPE). Historical writers b0a0304d, fbfbc89a and d4774569 store the requested basis with a negative capped credit, skipping zero-rounded rows including their reference. An absent reference thus cannot distinguish a prior tiny refund from a new request. Summing recorded basis alone cannot recover the missing amount. Adjustment ITEM_VALUE_REMOVED and processed admin COMMISSION_REFUND_BASIS may already reduce original accrual. Adding all such sources again would double count. Returns use accepted RETURN_AMOUNT and legacy admin basis may be unknown. Invoice generation consumes reversal rows, so zero entries also require billing validation.

Keep posted history immutable. Before enabling cumulative allocation, reconcile source references against original net accrual and invoice history in isolation, distinguish pre-accrual exclusions and unrecorded post-accrual basis, and define durable tracking even for zero credit. Block ambiguous historical cases for reconciliation. Separately verify no-snapshot order eligibility before legacy seller fee accrual. New BUYER_FEE_V1 snapshots must retain buyer-only fees. Do not infer seller charges from missing data.

### ST-10 · Lost checkout confirmation · Local candidate on d60b3933
Synthetic fetch persisted the first submission then dropped its response. Repricing the same cart or Buy Now draft selected another single delivery key and created a second synthetic order. Basket and pickup retained the key but reported only a payload conflict. The pending key now identifies buyer contact, seller/product lines, fulfilment, destination and payment independently of recalculated totals. Prices remain in the strict request. An already-recorded mismatch directs buyers to Order History. Only confirmed placement clears the key for a deliberate reorder.

The server scopes keys to the authenticated buyer and compares the entire request before pricing. Exact replay reloads the prior order or group. Quote validity is checked against current amounts at placement. A price conflict without a committed record can be retried with reviewed details. No read-only key lookup was found. Never automatically resubmit a stale payload or rotate a conflicting key. Recovery across tabs, cleared storage, pre-change fingerprints or changed purchase details is unverified. A changed-quote conflict cannot automatically clear the pending attempt after history review. Verify authenticated recovery before rollout.

Local evidence: four new scenarios failed before and passed after. All 20 checkout tests passed with Node/tsx, source TypeScript and buyer build passed. Actual draft and API functions used with synthetic storage and fetch. No authenticated browser, Spring or Oracle execution. Existing BuyerAccountPage dynamic import warning remains.

ST-10 follow-up supersedes the same-tab mismatch limitation above. After a recorded payload conflict, GET /buyers/me/checkout-confirmation?grouped=true|false uses the pending Idempotency-Key header, active buyer role and authenticated user ID. The V49 record and matching owned order must agree on operation. A no-store 200 returns only checkoutGroupId or orderId. Missing, uncommitted, ambiguous and wrong-owner records give an empty 404. Lookup failures leave the key pending. No OTP, email lookup, payload relaxation or schema change. The checkout prompt shows the confirmed prior reference. Cancel retains the key. Explicit separate purchase consent retires only the unchanged pending key and returns to quote review without placing an order.

Direct JDK 25 controller/service test passed with synthetic Spring authentication and H2 including a separate uncommitted connection. All 22 checkout checks passed with synthetic fetch and confirmation, TypeScript and buyer build passed. No HTTP security-chain, real dialog, Oracle or staging validation. Recovery depends on the existing exact conflict message. The browser fingerprint is a session-local index, not proof of ownership. A collision cannot override the server hash. Changed purchase details, cleared storage, another tab or an older fingerprint can miss a prior key. Reconcile outstanding attempts in history before rollout. Do not release until authenticated integration and upgrade behavior are verified.

ST-10 security and interaction review. A mixed-owner checkout group could satisfy the previous existence check. Recovery now rejects groups containing foreign or unowned rows. Exact replay verifies the owner of each returned order before constructing responses, including pickup. Single replay requires a standalone order. A missing key returns 400. The existing successful replay fixture now includes the same buyer ID as a persisted checkout.

Local JDK 25: 39/39 OrderServiceTest and CheckoutConfirmationTest checks passed. Standalone MockMvc exercised BuyerController with GlobalExceptionHandler and H2, including anonymous, seller, absent header, invalid key, operation mismatch, owned reference, no-store and actual POST conflict JSON. Synthetic principals do not exercise cookie authentication or the production filter chain. Chromium at 390×844 ran CheckoutModal with the real checkout hook and API code, synthetic context and intercepted requests. After lost response and repricing, cancel retained the key, consent returned to updated quote review and only manual resubmission generated a new key. Four manual submissions, four placement requests.

Upgrade gate: previous storage fingerprints are opaque and include mutable single-order totals. No reliable mapping exists after repricing. Do not discard or bulk reassign outstanding keys. Reconcile prior orders via authenticated history before any rollout to sessions with unresolved attempts. A fingerprint collision can route an attempt to mismatch handling, never an override of server payload validation. Separate tabs and changed purchase details remain outside this guarantee.

### ST-11 · P0 · Manual statement preview integrity · Local validation

Branch fix/reviewed-invoice on #527 101fc9e9. Prevent issuing against stale seller, date, filter or financial source state. The sole repository UI client clears selection-dependent data, locks controls during requests, validates amounts and rechecks the preview. The 500-row warning preserves existing reconciliation classifications. Manual issuance requires previewRevision, compared under seller lock before new invoice writes. Existing invoice replay and scheduled issuance retain their paths. No accrual, snapshot, tax, schema or commercial policy changes.

Local standalone Java 21 tests passed 46/46 including H2 Oracle-mode issuance, replay, one outbox event, equal-total source replacement, malformed, missing and cross-context revisions. Admin build, TypeScript, cleanup inventory and static checks passed, plus 57 Node checks and 7 intercepted Chromium tests. Admin JS 616.88 kB raw, 156.03 kB gzip with existing chunk warning. No CI, deployment or live verification.

Review coordinated client/API deployment and external callers. Buyer-fee posting and reversal lock the seller. Commission and delivery ledger inserts and commission reversals do not uniformly take that lock. A concurrent commit after source selection can leave a later source outside an issued period. Verify Oracle lock ordering and late-entry handling before release. H2 does not prove this concurrency behavior. Verify authenticated admin MFA and HTTP errors on staging when available. Keep the separate commission eligibility candidate blocked pending owner/CA basis evidence.

### ST-12 · P1 · Reviewed checkout amounts · Local validation

Branch fix/quote-parity on #527 b859c8e. The active modal already used the server quote for Buy Now and basket. The draft and standalone request also carried contradictory informational fields. At 390px Chromium displayed ₹45 in both cases but sent ₹20 for Buy Now or ₹55 for the basket. Both now send ₹25 delivery and ₹45 payable. Explicit free delivery is preserved. Draft bill and coupon discounts do not enter a reviewed request because the server quote currently includes neither. The cart labels its local estimate and defers final pricing to checkout. No API shape or server pricing change.

45 focused Java 21 tests passed using actual quote and order services with synthetic repositories and routing. ₹20 plus ₹2/km over 2.5 km produced ₹25 despite a ₹35 seller base. A changed charge returned conflict. A free threshold at subtotal waived delivery. Two sellers with ₹100 and ₹50 subtotals, first qualifying for free delivery, yielded ₹158.33 delivered versus ₹150 pickup. Existing positive multi-store fee guard remains. 32 frontend tests and four intercepted Chromium cases passed. TypeScript and buyer build passed with the existing BuyerAccountPage mixed-import warning.

Verify live route provider, Oracle rollback, direct payment and authenticated replay before release. Existing in-flight keys may encounter the strict prior-payload conflict after upgrade. Keep the existing recovery flow. Home and portal cart shortcuts still use pre-checkout estimates, including a BuyerHome file separately edited by #529. No staging or CI run for this candidate.

### ST-13 · P1 · Cart offer transparency · Local validation
- Branch `fix/cart-transparency`, based on #527 at `6c869d03`. SellerController manages bill offers. CheckoutQuoteService has no redemption path and OrderService writes zero bill and coupon amounts for new orders. Historical fields and campaign configuration remain intact.
- Cart and shared estimate now exclude unsupported bill and coupon reductions. Coupon application is disabled. Saved coupons can be removed. Local potential offers still inform the checkout warning. Product and negotiated prices remain included. Delivery is estimated until server review.
- Chromium with synthetic storage, real cart hook/drawer/modal and intercepted quote at 320/390/1280 px reproduced ₹45 versus ₹55 (₹20 items + ₹35 delivery less ₹4 bill and ₹6 coupon locally). Candidate shows ₹55 in both views. Seven browser cases and 49 focused Node tests passed, including saved coupon removal and negotiated pricing. TypeScript and buyer build passed with existing BuyerAccountPage mixed-import warning.
- Pending review, CI and authenticated staging validation. ST-12 recovery and live routing/payment gates remain. Redemption requires an approved server contract before enabling controls.

### ST-14 · P0 · Issued-month disclosure · Local validation

On #527 base 9f9a1e36, the admin monthly preview distinguishes the issued statement amount from remaining unbilled source rows. A nonempty list requires review even when its net is zero or negative. An empty result supplies no settlement evidence. The seller statement history only exposes issued documents. No new seller access, issuance, ledger changes or adjustments.

The source query and existing-statement lookup are separate reads. Refresh after concurrent issuance. An isolated H2 test reproduced ₹17 remaining unbilled after a ₹2 statement. Live incidence is unknown. Release remains blocked on approved late debit and credit treatment, source reconciliation and isolated Oracle month-end concurrency checks. The disclosure does not recover omitted charges.
