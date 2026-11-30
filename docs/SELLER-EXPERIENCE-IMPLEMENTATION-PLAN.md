# Seller Portal Redesign — Single-PR Implementation Plan

**Status (1 December 2026):** Core seller workspace implementation is merged in PRs #450/#451 and the unified visible order-card workflow is merged in PR #472. This document remains active only for the source inventory, unresolved ownership/security audit, accessibility/device acceptance and pilot/release gates; completed UI implementation requirements should not be reopened as new work.  
**Research refreshed:** 29 November 2026.  
**Repository audit baseline:** \`main\` at \`31b036e7744ec63809cd9508786600d86d3c8b8d\`.  
**Design-system companion:** [Seller Experience Design System](SELLER-EXPERIENCE-DESIGN-SYSTEM.md).  
**Existing operational reference:** [Seller Portal Operations Redesign](SELLER-PORTAL-OPERATIONS-REDESIGN.md).  
**Source inventory:** [Seller Portal Source Inventory](SELLER-PORTAL-SOURCE-INVENTORY.md) (partial W0 evidence; not a security sign-off).

This is the execution contract for one consolidated seller-portal implementation PR. The work is large, but must be delivered as ordered, independently testable vertical workstreams on one branch, with logical commits and explicit integration gates. Do not ship partial redesigns. Do not start implementation until preflight and unresolved product decisions are closed.

## Implementation progress — 29 November 2026

Implementation is underway in the same consolidated PR #450. The following source changes are present on the working branch:
- Added `SellerActionButton` with pending acknowledgement, `aria-busy`, live status text, focus-visible styling and reduced-motion spinner behavior.
- Added `SellerWorkspaceNavigation`: compact mobile workspace selector and responsive desktop navigation; navigation is extracted from the large portal component.
- Extracted `SellerOverviewWorkspace`, `SellerOrdersWorkspace` and `SellerInventoryWorkspace` from the portal orchestrator. Home now has task-first attention cards; Orders has search/status filters and distinct active/completed/cancelled queues; Inventory has responsive search/stock filters and labelled product actions.
- Updated SellerPortal to use the new navigation and action button, corrected Total Orders to use the full order collection, added refresh feedback, guarded overlapping order polling/mutations, and changed initial data loading to tolerate independent section failures while surfacing a retry warning.
- Added scoped pending states for order actions, product deletion, discount mutations, seller payment confirmation and child workspace return/payment actions.
- Added loading/refresh states to complaints, returns, payment records and purchase bills.
- Added post-failure authoritative read-back for seller document upload, shop address, store availability, product create/update/delete and discount create/delete; the UI preserves form input and instructs sellers to verify current server state before retrying.
- Fixed a validation-path bug where an invalid discount form could leave its create action permanently busy; validation now completes before the pending state begins.
- Persisted the last safe seller workspace in tab-scoped `sessionStorage`; the unfinished Add/Edit Product workspace is deliberately not persisted so a refresh does not imply that an unsaved form was retained.
- Added seller-scoped semantic CSS variables based on the existing Tailwind slate/blue/status palette; shared action buttons and workspace navigation now consume the focus-ring token without changing other portals.
- Added regression assertions for action accessibility, responsive navigation and order refresh/mutation behavior; updated the seller business-management test to follow the extracted navigation component.

**Remaining release gates:** complete the remaining W0 route/guard/API/DTO/service/repository/authorization/role/test inventory and explicit mapping of every seller mutation (partial source inventory is documented in `SELLER-PORTAL-SOURCE-INVENTORY.md`); complete semantic token adoption across remaining seller surfaces after palette/contrast audit; manual keyboard/screen-reader/contrast and real-device checks at 320/360/390/768/1024+ px and 200% zoom; low-end Android/slow-network validation; consented seller pilot and owner rollout approval. These cannot be truthfully closed by source edits or CI alone. No backend/API/schema/payment/auth/hosting changes are part of this implementation.

**Verification checkpoint:** exact-head CI/security/Docker workflows passed on `a8744bffd919da3e05f3dcd05ea14d2e8fce0175`. Subsequent implementation commits add seller mutation reconciliation, safe workspace persistence and regression assertions; those commits require a fresh exact-head workflow run. Do not treat the prior head's passes as verification of the new commits.

## 1. Outcome and hard boundaries

Deliver a coherent, mobile-first Seller workspace that makes the next operational task obvious, visibly acknowledges every action, and preserves existing seller capabilities and server-side rules.

**Preserve:** React 19, TypeScript, Vite, existing portal/build topology, routes and deep links, session behavior, API contracts, seller ownership checks, backend state machines, database, hosting and runtime topology. Keep one Spring Boot JVM and five enforced domains (Identity, Marketplace, Orders, Delivery, Daily Help); Communications remains a shared adapter.

Preserve seller-direct customer payments and seller-executed refunds. KuraliUpdates must not become an aggregator or hold seller funds. Preserve product validation, order transitions, accepted-negotiation snapshots, return eligibility/evidence, complaint SLA/suspension, seller commercial terms and invoice/OCR review controls.

**Out of scope:** native iOS/Android source, microservices extraction, new payment rails, ads, unsupported analytics, new notification delivery, bulk inventory ledger/import, new support-ticket system, new return/RTO policy, staff permissions. Future mobile work reuses terminology, tokens, workflows and state contracts but uses native navigation and controls.

No API, DTO, schema, payment/refund, auth/session, residency, hosting or runtime-topology change is authorized by this UX plan. Any such gap is a separately approved design decision.

## 2. Evidence baseline and current seller surface

### Source-verified at the baseline SHA

- Seller entry route: \`/seller\`. \`src/components/Seller/SellerDashboard.tsx\` is a compatibility export to \`src/features/seller/SellerPortal.tsx\`.
- SellerPortal owns tab/workspace state and loads seller, products, orders, discounts, documents, onboarding and payment data. It polls orders and payment data every 15 seconds while a seller is active.
- Existing tabs include overview, inventory, orders, add/edit product, discounts and chats. The portal imports dedicated workspaces for payments, returns, complaints and purchase invoices, plus address editing.
- Seller API clients include seller profile/products/orders/discounts/availability/address/onboarding/documents, seller payments, seller returns and seller purchase invoices.
- Complaints UI exposes status/deadlines and seller response. Returns UI exposes seller decision, pickup/receipt progress and seller-recorded external refund reference.
- The portal contains several local loading/saving/busy flags; there is not yet one consistent cross-screen action-feedback contract.

This is a focused source inspection, not an exhaustive route/API/authz/test audit. Before implementation, enumerate exact visible tab labels, conditional visibility, actions, DTOs, HTTP paths, permissions, state transitions and tests at the actual PR base. Some existing seller docs have older baselines; revalidate them.

### Existing workflows that must survive

- Orders: accept eligible orders and mark accepted orders ready for pickup; backend validates transitions.
- Returns: approve/reject item-level requests, monitor pickup/handover, confirm receipt/quantity/condition, prepare refund and record the actual external refund reference. No money moves through KuraliUpdates.
- Complaints: seller sees status/deadlines and responds; seller response does not itself resolve an Admin-owned dispute. SLA/suspension is server-side.
- Payments: preserve seller-direct fund flow, existing payment confirmation and supported commission/subscription ledger records. Never call seller-entered refund references platform-verified settlement.
- Purchase bills: preserve upload validation/scanning, OCR/manual fallback, seller correction and explicit confirmation before catalogue posting. OCR is a suggestion.
- Onboarding/documents: preserve status, correction/resubmission and seller ownership protections.
- Catalogue: preserve seller-owned CRUD, server-side price rules and current stock semantics.

### Explicitly unsupported

Do not create fake screens or locally simulated records for durable notifications/push, seller support tickets, carrier labels/manifests, bulk inventory movement/history/import, unsupported payout statements, profitability/return-rate analytics without complete data, RTO-before-delivery returns, advertising campaigns or staff management. Record future ideas with backend dependency and owner.

## 3. Target information architecture

Use seller language and task-first Home. Preserve existing deep links and capability while improving hierarchy. These are target navigation areas, not claims that each currently has its own URL.

| Area | Workspace | Seller job |
|---|---|---|
| Home | Today / needs attention, concise store summary | Know what to do next |
| Orders | Action queues, search/filter, order detail | Accept and prepare orders |
| Products | Catalogue, add/edit, stock attention, discounts | Keep listings accurate |
| Daily Help & conversations | Existing negotiation/chat capabilities only | Respond to current buyer requests |
| Returns | Request queue, case timeline, pickup/receipt/refund | Resolve eligible item returns |
| Complaints | Queue, deadline/status, response/history | Respond within SLA |
| Payments | Existing payment confirmation and supported ledger views | Understand seller-direct payments |
| Purchase bills | Upload, OCR/manual review, confirmed lines | Create seller-approved catalogue entries |
| Store & account | Availability, profile/address, onboarding/documents | Keep store information current |

Desktop: compact persistent navigation. Narrow screens: labelled menu/workspace switcher with current location and back navigation; do not force all workspaces into a crowded five-item bottom bar.

### Home content order

1. **Needs attention:** order actions, return actions, complaint deadlines, low/out-of-stock items, onboarding/document correction. Each item states what happened, what to do, urgency/deadline only when server-supplied, and links to the owning workspace.
2. **Store status:** open/closed and onboarding/approval state; explain closing the store does not cancel existing orders.
3. **Recent activity:** only from existing authoritative data; no fabricated event feed.
4. **Shortcuts:** add product, view orders, upload purchase bill, payments.
5. **Metrics:** only when definitions and source completeness are proven. No inferred revenue, margin or profit.

## 4. Screen-level specifications

### Home
- Section-level loading/empty/error states; partial failure must not blank successful sections.
- Prioritize by server status/deadline; never calculate SLA deadlines in the browser.
- Counts and destination filters use identical semantics.
- Refresh has visible pending/success/failure feedback.
- No financial aggregates without documented calculation and reconciliation source.

### Orders
- Preserve currently available order ID, item, buyer/delivery context, amount and server status.
- Search only supported fields; preserve filters/search when returning from detail.
- Render only actions valid for current state; server revalidates.
- Reconcile from authoritative response/reload before changing list bucket.
- Stale/conflicting transition refreshes state and explains what changed.

### Products / inventory / discounts
- Display existing DTO fields only. Preserve current title, price, stock and status semantics.
- Add/edit keeps current validation: title required; MRP and selling price valid/positive; seller price not above MRP; stock nonnegative; discount bounds enforced. Server remains authoritative.
- Field errors preserve user input. Disable only conflicting submit action while saving.
- Low/out-of-stock labels use existing selectors/thresholds; document and test them before changing.
- No bulk/history/import without backend contract.

### Negotiations / chats
- Preserve offer identity, message/history, expiry and accepted-offer semantics.
- Do not merge complaints and unsupported buyer messaging into a fake inbox.
- State comes from server data, not client-invented status.

### Returns
- Preserve all existing case states, item/quantity/condition rules, seller decision reason and pickup/receipt steps.
- Distinguish refund preparation from recording an external refund actually executed by seller.
- On timeout after refund-reference submission, reconcile case state before retry.
- Never change original payment mode or bypass receipt/accepted-quantity rules.

### Complaints
- Show order, issue type, description, status, first-response and escalation deadlines when present.
- Preserve response draft on pending/failure; prevent duplicate response.
- Explain seller response is not final dispute resolution. No UI action may clear suspension or resolve an Admin-owned case.

### Payments
- Explain seller-direct flow accurately. Separate customer payment confirmation, refund record, commission/subscription ledger and statement by actual source.
- Do not label seller-entered references as provider-verified.
- No commission/fee assumptions or commercial-term changes.

### Purchase bills
- Preserve MIME/signature/size constraints, malware scan fail-closed behavior, OCR/manual fallback and seller review of quantity/unit/MRP/selling price.
- No automatic catalogue publish or stock posting without seller confirmation.
- Explain unsupported fractional quantity/unit conversions.

### Store / onboarding / documents
- Preserve availability/address/re-verification, application status, document types/statuses and correction upload.
- Show server-provided reason and next step where available.
- Never expose private documents or cross-seller records.

## 5. Shared async action contract

Every meaningful mutation follows:

\`idle → acknowledged → pending → succeeded | failed | outcome-unknown\`

- **Immediate acknowledgement:** synchronously show pressed/selected state and contextual pending copy (e.g. “Saving stock…”). Never wait for network response before visible acknowledgement.
- **Pending:** disable only the conflicting action/resource; keep rest of page usable; preserve form input. Use indeterminate progress when duration is unknown. Determinate progress only with trustworthy total/completed values.
- **Success:** reconcile from server response, update related list/detail/count, then show contextual success.
- **Failure:** actionable message near control; preserve inputs; distinguish validation, session/auth, permission, conflict, rate limit, server and connectivity errors.
- **Unknown outcome:** timeout after dispatch is not proof of failure. Say “We could not confirm whether this was saved”; fetch current state or use an existing status endpoint before retrying money/order/return/complaint/irreversible operations.
- **Duplicate protection:** local in-flight guard plus disabled control. Backend idempotency is required for retryable high-impact mutations where supported/approved; UI disabling is not correctness.
- **Navigation:** operations that outlive component unmount need scoped operation identity/status and reconciliation. Do not persist secrets, document bytes or unnecessary personal data.
- **Refresh/reconnect:** polling/manual refresh must not overwrite active form input or newer mutation response.
- **Accessibility:** semantic controls, keyboard/focus, status text announced with suitable live region, reduced motion, non-colour-only states. Design target is 44×44 CSS px touch target; do not misstate this as WCAG AA minimum.
- **No fake progress:** no invented percentages or completion estimates.

Suggested reusable contracts (names illustrative; adapt existing conventions; do not add another UI library):
- \`SellerActionButton\`: idle/pending/success/disabled, action and pending labels, operation/resource key, accessible name.
- \`InlineActionFeedback\`: contextual pending/success/error/unknown and safe recovery.
- \`OperationNotice\`: page-level summary for operation surviving navigation, links to affected record.
- \`FieldErrorSummary\`: server validation mapped to fields without clearing values.
- \`ConfirmActionDialog\`: consequential/destructive action with explicit consequence and record context.
- \`AsyncOperationRegistry\`: only if current state architecture supports it; store safe operation metadata, never tokens or sensitive payloads.

Do not mandate Redux/Saga or a new state library. Prefer current state/query patterns unless preflight proves a need.

## 6. Design system and future mobile contract

See [Seller Experience Design System](SELLER-EXPERIENCE-DESIGN-SYSTEM.md). First inventory Tailwind/CSS/theme values and consolidate without accidental brand change. Token names and semantic meanings are shared; concrete web/native implementations may differ.

Shared across web/iOS/Android: terminology, workflow/status names, validation rules, semantic colour intent, spacing/type scale intent, icon meaning, action-feedback lifecycle, DTO semantics and accessibility intent. Adapted by platform: navigation, native controls, gestures, safe areas, keyboard handling, permissions, haptics, push surfaces and native camera/file picker. No native source work in this PR.

Mobile requirements: no horizontal page overflow at 320 CSS px; critical workflows not table-only; stacked cards/lists on narrow screens; sticky actions never cover fields; virtual keyboard does not hide submit/error; long text wraps; lists load incrementally; nonessential images/heavy sections deferred on slow networks. Strings/layouts tolerate English, Hindi and Punjabi expansion; legal/policy translation requires review.

## 7. One large PR execution model

**One implementation branch → one consolidated implementation PR → one coordinated release.** Workstreams are internal sequencing and commit gates, not separate production releases.

| Workstream | Dependency | Scope | Exit gate |
|---|---|---|---|
| W0 Preflight | First; no code before closure | exact route/component/API/role/state/test map; screenshots; baseline | all existing actions mapped; unknowns assigned |
| W1 Foundation | W0 | semantic tokens, responsive shell primitives, action feedback, error/empty/loading patterns | component tests + accessibility checks; no workflow change |
| W2 Navigation/Home | W1 | navigation, task-first overview and selectors | cards/counts match authoritative lists; no fake metrics |
| W3 Catalogue/Orders | W1; can develop alongside W2 | products, add/edit, stock attention, discounts, order list/detail | CRUD and permitted order transitions pass |
| W4 Conversations/Support | W1; integrate after W3 | negotiations, returns, complaints | state machines, deadlines, draft retention, duplicate/timeout recovery pass |
| W5 Money/Bills/Store | W1; integrate after workflow map | payments, commercial ledger, invoices, profile/address/docs | seller-direct semantics, scan/OCR and ownership invariants pass |
| W6 Integration/hardening | W2–W5 | operation registry if needed, polling/reconciliation, responsive/a11y/performance | full regression matrix green |
| W7 Pilot/release | Last | staging, synthetic seller tests, pilot, monitoring and rollback | owner sign-off, exact-head CI and release gates |

### Suggested ordered commits inside the one PR

1. \`docs: record seller baseline and acceptance matrix\`
2. \`feat(seller): add semantic tokens and interaction primitives\`
3. \`feat(seller): add responsive workspace navigation and Home\`
4. \`feat(seller): modernize catalogue and order workflows\`
5. \`feat(seller): modernize negotiations, returns and complaints\`
6. \`feat(seller): modernize payments, purchase bills and store settings\`
7. \`test(seller): add workflow, responsive and failure-state coverage\`
8. \`docs(seller): finalize source-backed implementation and operations docs\`

These are a suggested sequence, not a mandate to force unrelated commits. If a workstream discovers a missing backend capability, stop and record it; do not silently expand scope.

### Integration rules

- Base on current \`main\`; reconcile main changes before final verification.
- Use a feature flag only if an existing supported flag/config mechanism is found and safely scopes seller UI. A client flag is not a security boundary.
- If no safe flag exists, stage first and require explicit release approval; no parallel URL/route rewrite.
- Keep APIs compatible. Backend DTO/endpoint/schema changes need domain owner, separate design, security/data/legal review, migration and explicit approval.
- Integrate all workstreams into one coherent shell; no duplicate navigation or half-migrated legacy UI.
- Full PR passes gates before production rollout. A failed workstream blocks the whole PR unless owner explicitly narrows scope.

## 8. Mandatory preflight audit before W1

At the exact PR base, inspect and record:
1. Seller routes, aliases, redirects, guards, deep links, refresh/back behavior.
2. Navigation labels and conditional visibility by approval/onboarding state.
3. Seller components, hooks, context consumers, API clients and mutation call sites.
4. Every action's HTTP method/path, DTO, authorization, seller ownership, state transition, transaction, errors and idempotency.
5. Existing UI library, Tailwind/theme tokens, icon set, breakpoints and responsive behavior.
6. Unit/component/route/API/authz/E2E tests and actual gaps.
7. Polling, cancellation, stale response races, unmount/navigation behavior.
8. Feature flag/config mechanisms and deploy/rollback path.
9. Current CI/open PRs, exact base SHA, staging data classification and provider regions.
10. Reproducible desktop and 320/360/390 px baseline captures.

Existing seller docs are evidence but some have older source baselines. Reconcile every claim against exact PR base. Deep-research suggestions are not proof that a route, API or capability exists.

## 9. Verification matrix

| Layer | Required coverage |
|---|---|
| Build | TypeScript/lint where configured, each portal build, full frontend build |
| Components | immediate ack, pending, success, validation/server error, unknown outcome, duplicate click, keyboard, reduced motion |
| Routing | /seller, refresh/deep link, browser back, wrong role, expired session, pending/not-approved seller |
| Catalogue | CRUD, price/discount/stock boundaries, failed save retains input |
| Orders | search/filter, accept, ready-for-pickup, stale conflict, polling race, duplicate transition |
| Negotiations | offer/message state, expiry, accepted snapshot unchanged |
| Returns | every existing transition, invalid qty/condition, ownership, timeout on refund reference |
| Complaints | deadlines, empty/long response, duplicate, stale case, server-owned escalation/resolution |
| Payments | seller-direct destination, payment confirmation, ledger/refund wording, no fund movement |
| Purchase bill | MIME/signature/size, duplicate, scanner unavailable/infected, OCR/manual/low-confidence, seller confirmation |
| Store/onboarding | availability, address re-verification, document correction/upload, role/ownership |
| Responsive/a11y | 320/360/390/768/1024+ widths, keyboard, screen-reader status, contrast, 200% zoom, reduced motion, Punjabi/Hindi/English expansion |
| Resilience | slow network, offline pre/post dispatch, 401/403/409/422/429/5xx, reload/navigation while pending, polling race |
| Regression | buyer/delivery/provider/admin critical flows touched by shared shell/context |

**Release acceptance**
- 100% of source-inventoried seller capabilities retained and tested, or explicitly excluded with owner approval.
- Every state-changing action acknowledges immediately and has terminal state plus safe recovery.
- No duplicate submission for same resource/action; high-impact unknown outcomes reconciled before retry.
- No business-rule or payment/refund change.
- No critical keyboard/focus/contrast/name/screen-reader defect.
- No horizontal overflow at 320 px; critical workflows usable at 360 px and desktop.
- All required exact-head CI checks pass; skipped tests listed and not counted as passes.
- Mutating E2E uses isolated synthetic records only, with verified cleanup.

Performance: baseline on representative low-end Android and agreed throttled network first. Proposed target is actionable initial content within 3 seconds on agreed profile; record device, network, cache, p50/p75 and method. This is a project target, not a research guarantee.

## 10. Rollout and rollback

- Deploy to existing staging after exact-head CI; use synthetic/minimized data.
- Run read-only smoke, then authenticated seller journeys with isolated synthetic seller/order/product/return/complaint/invoice records.
- Pilot with a small consented seller group only after owner approval and privacy/data controls.
- Monitor JS errors, API 4xx/5xx, mutation latency, unknown outcomes, duplicate suppression, task completion and support contacts. Use correlation IDs; never log tokens, private docs, payment credentials or complaint contents.
- If safe feature flag exists, disable new UI and return to prior UI. Otherwise revert frontend deployment/commit.
- UI-only scope expects no DB rollback. Any separately approved backend/schema change needs expand/contract and forward-fix/rollback plan.
- Roll back for Critical/High authorization/data exposure, money-state mismatch, order/return corruption, inability to complete core tasks, or material error/performance regression.
- Verify rollback does not strand an in-flight operation; reconcile server state before retry.

## 11. Metrics

Baseline and pilot:
- time to identify next task from Home;
- completion time/interactions for accept order, update stock, respond to complaint, approve return and record external refund;
- acknowledgement latency, mutation p50/p95, unknown-outcome rate, duplicate attempts and retry success;
- completion, abandonment, validation errors and API failures;
- mobile/accessibility defects and seller support contacts;
- actionable-content performance under agreed low-end Android/network profile.

Set targets after baseline and seller validation; do not promise arbitrary “2–3 clicks” for every task.

## 12. Owner decisions required

- Final navigation labels/order and separation of Payments, Purchase bills and Store.
- Keep tab URL behavior or introduce nested seller routes (after compatibility audit).
- Whether a supported feature flag exists.
- Whether existing payment/commission/subscription payloads support a combined summary.
- Whether backend idempotency/operation-status work is required; define mutation and domain owner.
- Whether pilot uses real sellers and the consent/data/measurement protocol.
- Whether to later fund unsupported notifications, support tickets, bulk stock, analytics, payout statements, ads or staff access.

## 13. Research basis and source quality

Research is directional; source facts and business rules take precedence. Etsy seller help documents a “top tasks” dashboard. Apple HIG recommends determinate progress when amount of work is known. NN/g recommends immediate feedback. Primer explains why a visual spinner alone is insufficient for screen readers. Seller-platform examples inform familiar grouping but vendor-authored case studies and marketing articles are lower-confidence than official product documentation and platform guidance.

- Etsy seller dashboard help: https://help.etsy.com/hc/en-us/articles/360000343908-How-to-Use-Your-Dashboard-to-Manage-Your-Shop
- Apple HIG — Progress indicators: https://developer.apple.com/design/human-interface-guidelines/progress-indicators
- Nielsen Norman Group — Progress indicators: https://www.nngroup.com/articles/progress-indicators/
- Primer — Spinner accessibility: https://primer.style/product/components/spinner/accessibility/
- Shopify Polaris: https://polaris.shopify.com/
- WCAG 2.2 target size minimum: https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html
- Meesho seller redesign case study (vendor-authored): https://aurigait.com/case-study/marketplace-seller-portal-ux-redesign/
- Flipkart Seller Hub: https://seller.flipkart.com/

## 14. Governance and implementation handoff

The implementation PR must use the full [India PR Governance](INDIA-PR-GOVERNANCE.md) template. Assess applicable DPDP, Consumer Protection/E-Commerce, GST/TCS/invoicing, Legal Metrology/FSSAI where catalogue scope touches regulated goods, payment/fund-flow and Punjab/local requirements. Use official primary sources checked at PR time; distinguish in-force, future-effective, draft/proposed and announced. Obtain qualified advice where needed.

Map seller data purpose, retention, private-document access, vendors and environment regions. Production hosting target remains India; current staging region and unverified DB/storage/log/vendor locations must be reported accurately. Threat-model seller session/role, record ownership, uploads/downloads, complaint privacy, order/return mutation, replay/duplicate and payment/refund recording.

Update routes, labels, fields, DTOs, transitions, responsive/accessibility states, APIs, ownership, tests, release and rollback in the same implementation PR. Never run mutating tests against real/shared business records.

**This plan is documentation, not implementation evidence or legal approval.** Every test/deployment claim in the implementation PR must cite the exact head SHA and actual result.


## 29 November 2026 — uncertain mutation recovery hardening

On the continuing PR #450 branch, the following code-level gaps were closed without changing API or business semantics:
- Purchase-bill item confirm/skip and manual-line creation now reload the invoice after a failed request and explain that the seller must inspect the refreshed server status before retrying.
- Return actions reload the return queue after an action failure before showing retry guidance.
- Payment confirmation/refund actions reload payment records after an action failure before showing retry guidance.
- Order status and payment confirmation mutations in SellerPortal reload their authoritative collections after a failed request; the UI explicitly asks the seller to verify current status before retrying.
- Purchase-bill review fields now stack on narrow screens and use a three-column layout from the small breakpoint upward.
- Seller experience regression tests assert these reconciliation paths.

These are client-side recovery improvements, not backend idempotency guarantees. If a follow-up read also fails, the last known UI state may remain stale; the seller must manually refresh/check the authoritative record before retrying. Exact-head CI must be rerun after these commits. Manual accessibility, actual-device, performance, seller-pilot and rollout gates remain open and require human/owner validation.

## 29 November 2026 — follow-up implementation checkpoint

Additional uncertain-outcome gaps found during the PR #450 documentation/code review have been addressed in the same branch:
- Complaint response failure now reloads the complaint list and retains the seller's response draft. The UI instructs the seller to verify the server-owned case state before retrying.
- UPI destination save failure now reloads destination/payment settings and tells the seller to verify the persisted details and verification status before submitting again.
- Purchase-bill posting failure now reloads the invoice and bill list, retaining the invoice context where available and explicitly warning against resubmitting until the server status and inventory are checked.
- Regression assertions cover all three paths. These are client-side reconciliation improvements, not backend idempotency guarantees.

**Still not complete and release-blocking:** W0 remains a partial source inventory, not a signed-off exhaustive route/API/authorization/ownership/state-transition matrix. Token extraction/value mapping has not been done because the current brand/theme values and source-wide usage have not yet been audited. Navigation persistence, full mutation-state coverage across every seller action, manual screen-reader/keyboard/contrast review, 320/360/390/768/1024+ device checks, 200% zoom, low-end Android/slow-network performance baseline and owner-approved seller pilot remain open. Do not mark W0/W1/W6/W7 complete based on these focused changes or CI alone.

**Scope guard:** PR #450 remains a seller-web presentation/interaction change. Historical seller return/payment backend capabilities and migrations documented in older operational notes are not new changes in this PR. No backend endpoint, DTO, migration, payment/fund-flow, authorization, hosting or runtime-topology change is authorized here.


## Post-merge closure follow-up — 29 November 2026

PR #450 is merged as `4e2275b83ead897ef614eaa6a4fbedee26e742dd` and the six Vercel web projects reported READY on that commit. This follow-up is intentionally a separate PR.

Implemented in `feat/seller-security-accessibility-closure`:
- Re-read the seller controllers/services and documented the observed identity and owner-scope predicates for seller profile, products, orders, discounts, payment destinations, payments/refunds, complaints, returns, seller documents and purchase invoices in `SELLER-PORTAL-SOURCE-INVENTORY.md`.
- Added negative cross-store service tests for seller payment confirmation/refund and seller return approval/receipt/refund. Existing SellerService tests already cover cross-seller product update/delete, order status and discount deletion.
- Added visible labels for return rejection reason, return inspection notes, refund reference, complaint response and purchase-bill file selection; associated invoice upload help text.
- Added labelled modal-dialog semantics to the shop-address editor.
- Added a scoped semantic-token compatibility bridge for neutral seller surfaces/text/borders, global seller-control focus outlines and reduced-motion behavior.
- Extended seller experience regression assertions for these accessibility/token contracts.

The seller experience test is already registered in `.github/workflows/e2e-login.yml`; the new backend JUnit class is picked up by the existing Maven test phase. Exact-head CI is still required before merge.

**Still open and not represented as complete:** Oracle-backed two-seller integration/IDOR tests; full bargaining/chat and onboarding route/API trace; route aliases, browser history/deep links and expired-session transition audit; all service/repository indirect access paths; modal focus trap/restoration; actual keyboard/screen-reader/contrast review; 320–1024+ px and 200% zoom device checks; low-end Android/slow-network profiling; consented seller pilot and owner rollout approval. These require authenticated staging access, database-backed fixtures and/or human device testing. Do not infer them from source assertions or CI.


## Post-merge checkpoint — PR #451 (29 November 2026)

PR #451 is merged to `main` as `6a2045b201b248dd2ee093cdc1656cfcbd9a773e`. Its exact-head automated checks passed: backend Maven (478 tests), frontend TypeScript/regression/production build, browser Playwright E2E, dependency vulnerability scan, CodeQL Java/JS, OWASP ZAP staging baseline, Docker image fixture exclusion, complexity and source-size/duplication audits.

Implemented in #451:
- Negative cross-seller service tests for seller payment confirmation/refund and return approval/receipt/refund.
- Visible labels for seller return, complaint and purchase-bill controls; labelled address-editor dialog semantics.
- Scoped seller neutral-palette compatibility tokens, focus styling and reduced-motion behavior.
- Updated source inventory, design system, implementation plan, current-state and continuation docs.

Not established by this merge:
- Oracle-backed integration proof with two distinct seller identities or exhaustive HTTP/filter-chain/indirect-child-row authorization coverage.
- Full bargaining/chat and onboarding/document route-to-repository trace; deep-link/history/refresh/expired-session verification.
- Modal focus containment/restoration; manual keyboard/screen-reader and WCAG 2.2 AA contrast review.
- 320/360/390/768/1024+ px, 200% zoom, physical Android/iOS browser, low-end device and slow-network validation.
- Consented seller pilot, owner rollout approval or production deployment on the merge SHA.

**Next workstream:** build isolated Oracle-backed two-seller fixtures and complete the seller ownership matrix; keep manual accessibility, device/performance and seller-pilot gates explicitly open. Do not change seller-direct payment or seller-executed refund semantics.


## Follow-up UX implementation — four-section seller workspace

**Branch:** `feat/seller-simple-navigation-notifications-refunds`  
**Base:** `299ccb591edd1f636ee334bb0e176d02c89e2259`  
**Implementation checkpoint:** `6a920cfa3780d572ab6294770ce206a2bdc83da2` (initial code slice; exact-head CI pending)

This follow-up stays within the existing seller-web API and business-rule boundaries:
- Seller navigation is grouped into four primary sections: Home, Orders, Products, and Store & support. Contextual second-level links retain Overview, Orders, Returns & refunds, Inventory, Add/Edit product, Purchase bills, Discounts, Store settings, Payments & refunds, Customer issues and Buyer chats.
- Store open/close and shop-address editing are moved from the large banner into a dedicated Store settings workspace. Address-change re-verification warning remains explicit.
- Existing seller-direct payment records and refund actions are exposed in the normal Payments & refunds workspace. Refund execution remains external and seller-funded; sellers record the actual reference after executing the refund.
- Existing item-level physical return workflow remains under Orders → Returns & refunds. Its eligibility is still post-delivery and governed by configured category return policies.
- Inventory surfaces low-stock and out-of-stock counts as direct filters, and product cards label stock health clearly. Quantity changes continue through the existing product edit flow; no new mutation API, stock movement ledger or bulk import is claimed.
- New-order browser notifications are opt-in. The existing 15-second seller-page polling detects newly appearing order IDs and, when browser permission is granted and the tab is hidden, shows a notification containing only the order ID. Clicking it focuses the page and opens Orders. This is not a durable notification centre, push subscription or background delivery; the seller portal must remain open and authenticated.
- Customer complaints and buyer bargaining conversations are grouped under Store & support but remain separate workspaces backed by their existing APIs.

### Explicitly not implemented in this UI-only slice

- Pre-fulfilment, item-level out-of-stock partial refunds are not supported by the current seller payment API: existing payment refund actions are payment-record scoped, while physical return cases are post-delivery. Treating either as a partial order-item refund would risk refunding the wrong amount or recording a misleading state. A dedicated Orders-domain contract is still required for affected order item/quantity, buyer consent/notification, recalculated paid amount, idempotency, concurrency, seller ownership, audit and externally executed refund evidence. No automatic/platform fund movement is introduced.
- Durable background push, a persisted notification inbox, support tickets, combined chat/complaint conversation history, bulk stock import and stock movement audit remain out of scope pending backend contracts.

### Acceptance and evidence

- Exact-head frontend TypeScript, seller regression suite, seller portal build, browser E2E, backend verification and security scans must be checked on the final PR head.
- Validate four-section navigation at mobile and desktop sizes, browser refresh/session persistence, notification permission denied/granted behavior, click-through to Orders, polling cleanup and no duplicate first-load alerts.
- Validate low-stock/out-of-stock counts, direct filter actions, accurate per-product stock labels and empty filter states.
- Validate payment/refund workspace displays existing seller-funded actions without changing refund state semantics; run the already-defined synthetic return/refund lifecycle separately where an isolated staging fixture is available.
- Manual keyboard/screen-reader/contrast, 320–1024+ px and 200% zoom, physical-device/low-end Android/slow-network, Oracle-backed owner-IDOR and seller pilot gates remain human/database-backed and open until independently evidenced.
- No API, DTO, schema, migration, authentication, payment semantics, hosting, residency or runtime-topology change is included. No deployment or Oracle migration is claimed.


## Exact-head verification checkpoint — 29 November 2026

**PR #453 head:** `8f0a0bbb1a7eafea21fe5f593c2f9fa8577ec278`.

Automated workflows on this exact head completed successfully:
- Frontend checks: TypeScript, registered regression suites (including seller experience), and production build passed.
- Backend Maven verification: 478 tests, 0 failures, 0 errors, 0 skipped; `BUILD SUCCESS`.
- Read-only staging API smoke: 8 passed, 0 failed. Scope was liveness, database-backed readiness and anonymous-access guards; catalogue/availability probes were intentionally skipped.
- Browser E2E: 5 passed, 7 skipped. OTP-driven login scenarios remained skipped because staging email suppression/capture was not confirmed. The skipped tests are not passes.
- Dependency vulnerability scan passed.
- CodeQL JavaScript/TypeScript passed; CodeQL Java/Kotlin passed.
- OWASP ZAP staging baseline passed.
- Backend Docker image security gate passed, including image/build-context exclusion checks; source-size/duplication and TypeScript/Java complexity reports completed successfully.

This exact-head CI is not a manual seller acceptance, Oracle-backed two-seller authorization test, stock concurrency/ledger proof, screen-reader/physical-device/200% zoom test, seller pilot, or production deployment. No migration or deployment was performed. Pre-fulfilment item-level out-of-stock partial refunds remain unimplemented for the API-contract reasons above.


## 29 November 2026 — PR #453 pre-fulfilment unavailable-item workflow (implementation in progress)

This section supersedes earlier statements in this document that pre-fulfilment item-level partial refunds were not implemented. Source changes are present on the PR branch; exact-head CI and Oracle/runtime validation are pending.

### Approved product rules

- Buyer approval is not required when a seller records unavailable quantities after accepting an order.
- Accepted orders are prioritised at the top of the active seller order queue. Seller can open View order and inspect the immutable ordered product/quantity snapshot.
- Seller may report one or more unavailable order items and a partial unavailable quantity. Server-side ownership, state, quantity and money checks are authoritative.
- If payment has not been collected, the payable amount is reduced and no refund is created.
- If payment is confirmed as PAID, buyer supplies a UPI ID, GPay-linked mobile number or bank account details if not already available. Seller executes the transfer outside KuraliUpdates and records the actual transaction reference.
- If all order items become unavailable, the delivery fee is also removed/refunded and the order is cancelled. If only some items are unavailable, the delivery fee remains unchanged and the accepted order continues.
- Buyer can view unavailable quantities, adjusted payable amount and refund progress in order tracking. Buyer approval is not part of the state machine.

### Source changes

- Oracle Flyway V61: `SELLER_ORDER_ADJUSTMENT_BATCHES`, `SELLER_ORDER_ADJUSTMENT_ITEMS`, `SELLER_ORDER_ADJUSTMENT_EVENTS`, indexes and constraints.
- Backend: `SellerOrderAdjustmentService`, `RefundDestinationCrypto`, seller and buyer controller endpoints.
- Frontend: seller order queue prioritisation, order detail/item quantity view, unavailable item selection, external refund workflow; buyer order tracking refund-details form and status.
- API: seller adjustment list/create, destination reveal, start/complete/failed external refund; buyer adjustment list and destination submission.
- Crypto: refund destination payload is AES-GCM encrypted at rest using a domain-separated key derived from `app.jwt.secret`; buyer/seller list responses expose only masked destination. Full details are returned only from an explicit, audited seller reveal action. No bank details are included in notice text or event details.
- Buyer notice events are queued in the existing `ADMIN_ORDER_NOTICE_OUTBOX`. The outbox does not itself prove email/SMS delivery; the buyer tracking UI reads the durable status.
- Added a crypto round-trip/tamper JUnit test and seller experience source regression assertions.

### Refund amount and state rules

- Each unavailable quantity is priced from the immutable `ORDER_ITEMS.TOTAL_PRICE` snapshot, prorated by original quantity and the order-level bill/coupon discount factor. Amounts are rounded to two decimal places.
- If every order item is unavailable, the delivery fee is added to the removed value once. Otherwise the delivery fee is retained.
- The batch records original total, removed item value, refund amount and adjusted payable. `ORDERS.TOTAL_AMOUNT` is updated to the current payable; adjustment batches retain the original amount and append-only item/event evidence.
- Paid workflow: `REFUND_DETAILS_REQUIRED → REFUND_READY → REFUND_PENDING → REFUND_REPORTED`. A failed attempt may return to `REFUND_READY` only after the seller explicitly confirms no transfer completed.
- Unpaid workflow: `NO_REFUND_REQUIRED`; unpaid UPI payment amount is recalculated, and the pending payment record is cancelled when all items are unavailable.
- A separate existing admin refund or legacy seller payment refund blocks this new workflow to avoid overlapping refunds.

### Negative-path controls

- Seller must be approved and own the order; order must be `ACCEPTED_BY_SELLER` and not dispatched.
- Seller row and order row are locked; item rows are locked; duplicate item IDs, zero/negative quantities, over-ordered quantities and repeated unavailable quantities are rejected.
- Seller-scoped idempotency key is required and rechecked after locks. Existing open refund cases block another adjustment batch for the same order.
- Duplicate refund transaction references are rejected. Refund completion requires a non-empty actual reference. Failed transfer retry requires explicit confirmation that no transfer occurred.
- Buyer reads and destination submission are restricted to the owning buyer. Seller reads and actions are restricted to the owning seller.
- Bank account/UPI/GPay destination data is encrypted at rest; ordinary lists are masked; full destination reveal is explicit and audited.
- Seller-reported completion is not represented as bank-verified completion. No platform wallet, escrow, payment aggregator or automatic transfer is introduced.

### Release gates and known limits

- Current source does not prove V61 was applied to Oracle. No migration, staging transactional journey or production deployment is claimed.
- Exact-head Maven/frontend/E2E/security workflows must pass before the PR can leave draft.
- Add/verify backend service/controller negative tests for ownership, lock races, idempotency, amount calculation, quantity accumulation, duplicate references, encrypted destination access and refund state transitions.
- Validate Oracle behavior for `FOR UPDATE`, unique indexes, migration upgrade/rollback and precision/rounding on isolated synthetic data.
- The existing notice outbox delivery worker/provider is not verified; buyer tracking read is the reliable in-app surface.
- Bank/UPI transfer execution and verification remain external seller responsibilities. Key rotation for `app.jwt.secret` must preserve the ability to decrypt outstanding destination ciphertext; a controlled key-version/rotation plan is required before production.
- Manual accessibility, device/slow-network checks, two-seller Oracle authorization matrix, seller pilot and production rollout approval remain open.


### Exact-head CI checkpoint — PR #453, 29 November 2026

Latest inspected head: `566a2895af5ded168dff40d720ff053e53876129`; exact-head workflows were queued and must be rerun/inspected. Intermediate head `84b6e777b923abcfaba547c1aee00ae46bf4caa4` (full SHA `84b6e777b923abcfaba547c1aee00ae46bf4caa4`) passed frontend checks and backend Maven (487 tests, 0 failures/errors/skips). Browser E2E was cancelled by newer commits; not a pass. Later source changes to refund amount breakdown and UPI payment-state guards are not covered by that intermediate result.


### Cross-workflow safeguards and exact-head verification — 29 November 2026

- The existing whole-payment seller refund request/initiation is blocked when an item-level unavailable-product refund amount exists. Both buyer request and seller initiation lock the order and check the adjustment ledger to serialize the competing workflows.
- Physical return requests subtract unavailable item quantities and previous active return quantities. Buyer return eligibility exposes the remaining returnable quantity. Return amount uses the same prorated order-level bill/coupon discount factor as the pre-fulfilment item adjustment.
- Verified head `a62f04171959f3cadf22c5e4c478a8c6f6c20ca8`: frontend checks/build passed; backend Maven 490 tests, 0 failures/errors/skips; read-only staging smoke 8/8; browser E2E 5 passed and 7 skipped (OTP email suppression/capture not confirmed); dependency, CodeQL Java/Kotlin + JS/TS, OWASP ZAP, Docker image exclusion, complexity, source-size/duplication and synthetic-session preflight passed.
- CI does not apply or validate V61 on Oracle and does not establish the full transactional seller/buyer journey. Keep the PR draft until Oracle migration rehearsal, two-seller concurrency/authorization and transactional staging checks are complete.


### Final PR #453 exact-head verification — 29 November 2026

- Latest source head: `e5bbe29b207b72bf065ef40bca46243ac2a6bb6a`.
- Frontend TypeScript, registered regression tests and production build: passed.
- Backend Maven: `BUILD SUCCESS`; 490 tests, 0 failures, 0 errors, 0 skipped.
- Read-only staging API smoke: 8 passed, 0 failed. Only liveness, database-backed readiness and anonymous-access guards were exercised; catalogue/availability probes were intentionally skipped.
- Browser E2E: 5 passed, 7 skipped. OTP-driven login/transactional scenarios remain skipped because staging email suppression/capture is not confirmed. Skipped scenarios are not passes.
- Dependency scan, CodeQL Java/Kotlin and JavaScript/TypeScript, OWASP ZAP staging baseline, Docker image/build-context exclusion checks, source-size/duplication, TypeScript/Java complexity and role-session/synthetic-fixture preflight: passed.
- The E2E job uploaded its Playwright report artifact. The separate private-report publication check was skipped by workflow configuration.
- V61 has not been applied to Oracle. No Oracle transactional migration test, full authenticated buyer/seller adjustment/refund journey, two-seller Oracle IDOR/concurrency matrix, bank/UPI verification, production deployment or seller pilot is claimed.
- PR #453 remains draft/unmerged pending Oracle and manual release gates.
