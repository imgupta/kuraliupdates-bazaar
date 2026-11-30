# Seller operations — consolidated reference

> Consolidates seller business management, onboarding/CRM and portal operations. Original sections are retained to preserve functional detail. See `CURRENT-STATE.md` for latest merge status; code and API remain authoritative.



---

## Source: `SELLER-BUSINESS-MANAGEMENT.md`

# Seller Business Management

## Product principle
KuraliUpdates is designed for local shops. Seller workflows should be mobile-first, guided, low-jargon and reversible. The seller remains the source of truth for purchase quantity, MRP and selling price. OCR never publishes inventory by itself.

## Purchase bill workflow (V54 + V55 + V56)
1. Seller uploads a JPG/PNG/PDF bill from the authenticated seller portal.
2. Backend validates MIME allow-list, file signature and 5 MB limit, computes SHA-256, and rejects duplicate uploads for that seller.
3. Original bill is stored in a seller-owned Oracle BLOB row. Invoice queries always scope by authenticated seller ID.
4. JPG/PNG are sent to Google Cloud Vision when `SELLER_INVOICE_VISION_API_KEY` is configured. PDFs first use local embedded-text extraction; scanned PDFs render up to ten pages for Vision OCR when the key is configured. If OCR is unavailable, the seller uses manual review.
5. OCR text is converted into best-effort candidate lines. OCR does not reliably infer quantity, unit or MRP; these values must be reviewed by the seller.
6. Seller can skip non-product lines, add manual lines, and confirm quantity, MRP and selling price.
7. Discount percentage is calculated from MRP and seller selling price. Confirmed lines are added to seller catalogue only after explicit seller action.
8. Invoice and line states remain auditable in `SELLER_PURCHASE_INVOICES` and `SELLER_PURCHASE_INVOICE_ITEMS`.

### OCR configuration
Set `SELLER_INVOICE_VISION_API_KEY` in Render backend environment. Keep the key server-side; never expose it in Vercel/frontend variables. Also configure `CLAMAV_HOST` (and optionally `CLAMAV_PORT`, `CLAMAV_TIMEOUT_MS`) for the ClamAV service. Invoice uploads fail closed with HTTP 503 when the scanner is unavailable or not configured; infected files are rejected. Google Cloud Vision billing, quotas, data-processing terms and retention must be reviewed before enabling for production sellers. Without the key, manual entry remains available.

### Current constraints
- Scanned PDF OCR is limited to the first ten pages per upload to bound image processing and Vision API cost. PDFs without an embedded text layer require the Vision key; otherwise they remain in manual-review mode.
- OCR row parsing is heuristic; it must be treated as suggestions only.
- This first flow creates new catalogue products. Existing-product matching, barcode lookup, weighted/decimal inventory posting, multi-pack conversion and purchase-cost history are future improvements.
- The first inventory posting path requires whole-number stock quantities. Do not use it for fractional weights until unit-aware inventory is implemented.
- Invoice malware scanning is enforced through ClamAV and fails closed. Define invoice retention, deletion, backup and access-audit controls before production rollout.

## Seller commercial terms
- `SELLER_COMMERCIAL_TERMS` stores effective-dated COMMISSION, SUBSCRIPTION or HYBRID terms; later plan changes append a new effective date rather than overwriting older effective-date rows; an existing row for the same date can be corrected.
- V54 deliberately does not assign a default commission. Sellers remain `AWAITING_ADMIN_CONFIGURATION` with no commission accrual until an admin sets a custom plan and effective date. V56 adds effective-date history and enforces one terms row per seller/effective date. Admin configures the custom rate, plan and monthly fee through `PUT /api/v1/admin/sellers/{sellerId}/commercial-terms`.
- Seller can view terms at `GET /api/v1/sellers/me/commercial-terms` and current ledger rows at `GET /api/v1/sellers/me/commission-ledger`.
- Commission is accrued once after an order is delivered and paid. When a seller records the actual external refund for a return, a proportional negative commission reversal is added using the return ID as its idempotency reference.
- A monthly job issues invoices on the first day of each month (Asia/Kolkata) for active SUBSCRIPTION/HYBRID terms with a positive monthly fee. Admin can manually generate/retry a period, list invoices and record an external payment reference. The payment record offsets the subscription ledger charge; the platform does not debit or collect money automatically.
- Sellers can view their subscription invoice history and commission/subscription ledger in the seller portal.
- Customer payments remain seller-direct. KuraliUpdates does not collect or deduct seller commission from buyer payments.

## Production gates
- Rehearse V54, V55 and V56 on an isolated Oracle database and verify BLOB upload, duplicate handling, commission idempotency, multiple return reversals, subscription invoice uniqueness, payment-reference uniqueness, rollback and migration recovery.
- Configure and test Google Vision using synthetic invoices; verify low-confidence/incorrect OCR handling.
- Finalize invoice retention, deletion, backup and access-audit controls before real invoice upload is enabled.
- Add product matching and unit-aware stock before enabling broad grocery inventory migration.
- Validate commission basis and return proration against the final seller agreement and GST/accounting policy.
- Have Indian CA/legal review subscription/commission invoicing, GST treatment and seller agreement terms.


## OCR accuracy and document classification — 30 November 2026
- Camera capture and existing photo/PDF selection are separate seller actions.
- OCR candidates must appear below a recognizable item/particulars table header and contain quantity, rate and amount columns.
- POS/restaurant receipt signals (table, covers, waiter and thank-you receipt wording) classify the document as a sales receipt and produce zero inventory candidates.
- Business identity, GST/VAT identifiers, contact details, invoice metadata, tax summaries and grand totals are not product rows.
- OCR candidates remain suggestions only; seller review and explicit confirmation are still required. Generic descriptions remain a manual-review decision.
- API errors parse common Spring error payload shapes and provide readable status-specific guidance, especially after server errors.
- The uploaded example is represented by synthetic OCR text tests only; the original image is not committed.



---

## Source: `SELLER-ONBOARDING.md`

# Seller onboarding, CRM and compliance workflow

> Current implementation checkpoint: 17 November 2026. See [Implementation Baseline — November 2026](IMPLEMENTATION-BASELINE-2026-11.md) for the wider product, security and release context.

## Lifecycle

1. Seller lead is created and contact verification is completed through the configured OTP flow.
2. A verified lead is linked to the seller application; the verified email/mobile identity cannot be silently changed in a lead-linked application.
3. Seller completes the four-step application with shop/business identity, location, conditional compliance information, operating hours, shop photo and agreement acceptance.
4. Seller or Admin CRM uploads applicable documents. Seller continuation is provided through a one-time token; the token is cryptographically hashed at rest and expires after 30 days.
5. Documents are checked for allowed type/size/signature and malware-scanned.
6. Admin reviews application, documents and audit history; correction/rejection reasons are returned through the application workflow.
7. Admin approval activates the seller. Pending/rejected sellers must not publish or fulfil live orders.

## Current registration and CRM behavior

- Contact: full name, email and mobile, with contact verification in the lead/application flow.
- Business: shop name/category, constitution and registered legal name where requested by the application.
- Shop: shop number, ward, street/locality, PIN, map coordinates/address and optional landmark according to the current form.
- Operations: opening/closing times and weekly closed day.
- Agreement: seller personally accepts the terms in the continuation flow; preserve the accepted version/evidence.
- Admin CRM: assisted application creation/editing, assignment, continuation link, document review, correction status and application audit history.
- Seller wizard: four steps; the service-area availability gate belongs to the shop-location step, not the initial contact step.

## Conditional compliance

- GSTIN is optional where the seller is not legally required to register. Format validation is not government verification.
- FSSAI applies to relevant food businesses/activities as required by law; it is not a blanket requirement for every seller.
- PR #365 adds admin-configured GST applicability and FSSAI-required seller categories, and seller registration enforces those configured requirements. Correctness depends on legally reviewed configuration; category keyword matching or a form-level check is not a legal determination.
- Trade/shop licence, Udyam and other registrations depend on business type, activity and applicable rules.
- Do not collect Aadhaar or sensitive identity data without documented lawful basis and secure handling.
- Minimum-age/minor policy is configurable metadata only. No DOB/age-assurance or verifiable parental-consent workflow is implemented; minors must remain disabled.

## Document storage, scanning and access

- Seller documents are stored privately in Oracle BLOB storage; they must not be exposed through public URLs.
- Allowed uploads: PDF/JPEG/PNG, maximum 5 MB, with content-type and file-signature checks.
- New uploads are quarantined until malware scanning reports CLEAN. Scanner absence, timeout, protocol error, infection or indeterminate response leaves the document unavailable (fail closed).
- Only clean documents may be downloaded or verified by Admin. Responses should retain safe content-disposition and nosniff protections.
- Seller can upload corrections/resubmissions; previous document records remain as history. Do not assume old files are automatically deleted or superseded under a retention policy.
- Admin CRM supports assignment, document verification/rejection with reason, clean-file download and application audit-history viewing.
- File size/type/signature checks and malware scanning do not prove document authenticity or legal sufficiency. Oracle encryption at rest and transport TLS do not equal application-layer document encryption.

## Approval checklist

- Shop-front photo present and reviewed.
- GST evidence reviewed when GST registration is supplied/required.
- FSSAI evidence reviewed when required for the seller's food activity.
- Business/shop profile complete and no unresolved review flags.
- Agreement version and acceptance evidence retained.
- Reviewer identity, timestamp, decision and reason recorded.

## Known gaps / acceptance criteria

- [x] Admin CRM supports assisted seller application, seller continuation and review workflow.
- [x] Verified lead is linked to the application; verified contact identity is protected from silent changes.
- [x] Document type/size/signature validation and fail-closed malware quarantine.
- [x] Admin document review, correction/rejection and application audit-history workflow.
- [x] Configurable GST/FSSAI requirements enforced during seller registration (legal correctness of configuration remains a human/professional responsibility).
- [ ] Append-only document-level audit history for every upload, view, download, scan, verify, reject and delete action; application audit history is not necessarily a complete document access log.
- [ ] FSSAI expiry capture/revalidation and blocking behavior where legally required.
- [ ] Centrally maintained, legally reviewed category-to-compliance mapping; avoid relying on free-text heuristics.
- [ ] Formal document supersession/deletion and retention lifecycle.
- [ ] Decide application-layer encryption/key rotation from threat model.
- [ ] Retention, deletion, access revocation, backup expiry and incident-response evidence.
- [ ] Oracle BLOB round-trip and full authenticated seller-to-admin CRM lifecycle verified on the designated staging database.
- [ ] Complete role/record-owner negative tests and transactional E2E for correction, resubmission, approval and rejection.

## Legal review

Indian counsel/accounting professionals should review seller agreement, marketplace disclosures, GST/FSSAI applicability, consumer grievance/refund process, privacy/DPDP obligations, retention and contracting entity before public onboarding. This is an engineering workflow, not legal advice or a legal-compliance certificate.



---

## Source: `SELLER-ONBOARDING-CRM-IMPLEMENTATION.md`

# Assisted seller registration and onboarding CRM — implementation PR

**Branch:** `feat/assisted-seller-registration-crm`  
**Target:** `main`  
**Status:** Implementation candidate; CI and staging verification required.

## Included in this consolidated change

- Create a seller onboarding lead when the applicant validates contact details.
- Send email and SMS OTPs before allowing the applicant to enter shop/business details.
- Verify both OTPs server-side and bind the verification result to the lead ID and normalized email/mobile.
- Require the verified lead ID when creating the seller profile; a missing, unverified or mismatched lead is rejected.
- Allow the applicant to request a callback only after both contact methods are verified and explicit callback consent is given.
- Add an admin-only CRM queue with status/search filtering, contact verification and consent visibility, assignment, follow-up date/time, status updates, call notes and outcomes.
- Persist lead notes and audit events separately from seller application/document approval.
- Add an additive Oracle Flyway migration V27.

## API surface

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/seller-registration/leads` | Create or resume a contact lead |
| POST | `/seller-registration/leads/{leadId}/send-contact-otps` | Send registration-purpose email and mobile OTPs |\n| POST | `/seller-registration/leads/{leadId}/verify-contact` | Verify email and mobile OTPs |
| POST | `/seller-registration/leads/{leadId}/callback` | Record explicit callback consent |
| GET | `/admin/seller-leads` | Admin CRM queue with status/search/page/size |
| PATCH | `/admin/seller-leads/{leadId}` | Assignment, status and follow-up |
| GET | `/admin/seller-leads/{leadId}/notes` | Read internal notes |
| POST | `/admin/seller-leads/{leadId}/notes` | Add internal call note/outcome |

Seller registration sends OTPs through the existing OTP delivery service using dedicated `SELLER_EMAIL` and `SELLER_PHONE` OTP purposes. This prevents ordinary login OTPs from satisfying seller-registration verification. The verified lead endpoint is called before business details. The final `/auth/verify-otp` request includes `leadId`; the backend validates that the lead is verified and matches the email/mobile before completing seller provisioning.

## Security and data handling

- OTP values are never persisted in the lead tables or included in lead responses.
- OTP hashing, expiry, attempt limits and resend cooldown remain in the existing OTP service.
- Admin endpoints are under `/admin/**` and protected by the existing ADMIN role policy.
- CRM contact links are disabled until mobile verification and explicit callback consent are both present.
- CRM notes are admin-only and separate from seller-facing application data.
- Seller document scanning, review and seller activation gates are unchanged.
- Unverified abandoned leads can be visible to admins, but contact is disabled.
- No secrets, live OTPs, seller documents or real applicant records are included in this change.

## Deployment gates — do not skip

1. Confirm MSG91 SMS auth key and approved template ID exist in the intended Render staging service. Do not commit or print secrets.
2. Confirm Resend and MSG91 delivery with synthetic test identities.
3. Confirm the intended Oracle staging schema is isolated and backed up; verify restore evidence before applying V27.
4. Confirm private ClamAV is healthy before exercising document upload/approval flows.
5. Run backend tests, frontend type-check/build, route regression tests and Playwright.
6. Exercise lead start, both OTPs, callback consent, admin assignment/notes/follow-up and seller submission using synthetic data.
7. Confirm seller approval still requires the existing document scan and human-review gates.
8. Record staging evidence and rollback steps before enabling the workflow for real merchants.

## Known rollout constraints

- SMS delivery is implemented through the existing MSG91 integration, but this repository change cannot prove that the Render environment has valid provider credentials/template configuration.
- Callback consent is stored with timestamp and version. A broader data-retention schedule and privacy-notice wording still need business/legal approval before public rollout.
- The CRM uses the existing ADMIN authorization boundary. If onboarding agents need separate non-admin access, introduce a dedicated permission/role policy rather than granting them seller approval privileges.
- V27 is additive and has not been applied to any database by this PR.



---

## Source: `SELLER-PORTAL-OPERATIONS-REDESIGN.md`

# Seller Portal Operations Redesign

> **Current implementation plan:** use [Seller Experience Implementation Plan](SELLER-EXPERIENCE-IMPLEMENTATION-PLAN.md) for the consolidated one-PR execution sequence and acceptance gates, and [Seller Experience Design System](SELLER-EXPERIENCE-DESIGN-SYSTEM.md) for shared interaction/token/accessibility contracts. This document retains its historical capability audit and implementation notes; revalidate its older source baseline against the implementation PR base before treating individual details as current.

## Purpose

Upgrade the seller workspace from a collection of basic tabs into an operational home for KuraliUpdates local merchants. This is a capability-led redesign based on public seller documentation from Amazon Seller Central, Flipkart Seller Hub / Marketplace Seller APIs, and Flipkart Commerce Cloud seller-management documentation, adapted to KuraliUpdates' seller-direct payment and local fulfilment model.

## Current-source audit (main baseline: f86d5bc4868a886966efac4ea38f86a12942bf23)

### Existing capabilities verified in source

- Seller profile, approval state, onboarding document status and correction upload.
- Store open/close and shop address update (address change resets location verification).
- Product create/edit/delete with seller ownership checks and server-side price validation.
- Seller order list, 15-second polling, accept order and mark ready for pickup.
- Seller-direct UPI destination setup and UTR confirmation/rejection.
- Bargaining inbox and existing seller discount rules.
- Seller payment API already supports seller-funded refund request actions: initiate, reject, and record an external refund reference on completion.
- Backend seller order transitions are intentionally restricted to PLACED -> ACCEPTED_BY_SELLER -> READY_FOR_PICKUP, with eligible unpaid cancellation and stock restoration. Paid orders cannot be cancelled through this status endpoint.

### Gaps confirmed in source

- Seller portal mounted SellerPaymentWorkspace with hidePaymentRecords=true. This hid the payment records and refund actions from the normal seller UI.
- No dedicated seller return/RTO case API or item-level return entity/workflow was found in SellerController/SellerService.
- Order list had no search or status filter and separated only active vs completed orders.
- No dedicated overview/action queue or low-stock/out-of-stock attention summary.
- Inventory is a simple product card list; no bulk stock import, stock movement ledger, reservation/adjustment reason or stock history endpoint was found.
- No seller-facing support ticket workspace, listing moderation queue, downloadable invoices/packing slips, or payout statement/reconciliation workspace was verified in the seller API.
- Analytics such as net sales, contribution margin, return rate and fulfilment SLA cannot be truthfully calculated from the current seller API payload alone.

## Market capability benchmark and KuraliUpdates fit

| Capability | Common seller-platform pattern | KuraliUpdates decision |
|---|---|---|
| Operations overview | Actionable new-order, dispatch and stock queues | Implement summary/action queue from current API data |
| Orders | Search, filters, lifecycle actions, detail and exception visibility | Improve search/status filtering and preserve backend-authoritative state transitions |
| Returns / refunds | Return reason, decision window, reverse movement, receipt, refund state | Expose existing seller-funded refund actions; physical returns/RTO require a dedicated backend case model and policy |
| Inventory | Stock health, bulk adjustment, history, out-of-stock suppression | Add visible low/out-of-stock attention; do not fake history or bulk actions without backend support |
| Catalogue | Listing lifecycle, quality/compliance feedback, bulk edits | Keep current CRUD; future moderation/bulk support requires backend contract |
| Payments | Payment confirmation, statements, deductions and refund reconciliation | Keep seller-direct UPI, show payment records and refund references; no platform custody |
| Notifications | New order, cancellation and customer-issue alerts | New orders, newly observed cancellations and rising unresolved-issue counts create an in-page alert with an audible reminder every eight seconds until acknowledged; browser notification for new orders is permission-gated. Existing 15-second polling remains. This is page-session only: background push, durable inbox, return/listing/payout event delivery and closed-browser delivery are not implemented. |
| Analytics | Sales, SKU performance, cancellations, return and SLA metrics | Show only counts supported by seller orders/products; no fabricated margin or ratings |
| Support | Ticket IDs, status, escalation and seller help | Requires support API; do not fake a local-only ticket workflow |

## Implemented in this PR

- Seller portal now opens on an operational Overview.
- Overview surfaces order acceptance, ready-for-pickup, low-stock and out-of-stock counts with navigation into the relevant workspaces.
- Overview includes actionable order and inventory attention lists.
- Orders workspace adds search by order ID, buyer and delivery address plus status filtering.
- Seller navigation is a compact, horizontally scrollable, sticky workspace bar suitable for mobile.
- A dedicated Returns & refunds workspace exposes item-level return cases and the reverse-pickup/refund lifecycle.
- The refund workspace clearly states that refunds are seller-funded and KuraliUpdates does not transfer funds.
- UPI destination setup remains in Payments & UPI; no payment destination or custody model changed.

## Physical return and refund workflow implemented in this PR

Oracle migration V51 adds SELLER_RETURN_CASES and SELLER_RETURN_EVENTS. V52 adds durable ORDERS.DELIVERED_AT plus KU_RETURN_POLICIES and append-only KU_RETURN_POLICY_EVENTS. Root admins can manage a global default and category-specific returnability/window rules from Seller Management → Category return policies. The backend exposes buyer, seller and delivery-agent endpoints with role checks and resource ownership checks.

1. Buyer creates an item-level return request against an order item and quantity. The order must be DELIVERED (or COMPLETED), the buyer must own it, category must be returnable, the configured calendar-day window must not have expired from DELIVERED_AT, and previously active returned quantities are deducted from the available quantity.
2. Seller reviews the request and approves or rejects it with a reason.
3. An ACTIVE, available delivery agent sees approved pickup jobs, claims one, records collection proof, then records seller handover proof.
4. The case moves to HANDED_TO_SELLER after agent handover. The seller then confirms physical receipt, condition and accepted quantity; zero accepted quantity enters RECEIPT_DISPUTED and blocks refund.
5. Seller initiates refund preparation only after confirming receipt. Refund amount is recalculated from accepted quantity; the seller executes the refund outside KuraliUpdates, then records the actual refund reference.
6. The backend enforces that the recorded refund method matches the original order payment method (UPI or COD). It does not initiate or move money.

The seller UI now supports approve/reject, tracking pickup progress, seller-side condition/quantity confirmation, preparing the refund after receipt, and recording the refund reference. Delivery-agent assignment uses the same ACTIVE profile/availability rule as ordinary delivery jobs. The delivery API exposes available, assigned, claim, pickup and handover operations. Buyer API exposes request and return-history operations.

Return states: REQUESTED -> APPROVED -> PICKUP_ASSIGNED -> PICKED_UP -> HANDED_TO_SELLER -> RECEIVED_BY_SELLER -> REFUND_PENDING -> REFUNDED; zero accepted quantity enters RECEIPT_DISPUTED.; seller rejection ends at REJECTED. Every state change writes an event record.

### Boundaries and remaining work

- Return eligibility requires a delivered/completed order. Root admins can configure a global default and category-specific returnable flag/window (1–90 days when enabled; 0 days allowed only when disabled). Policy updates are audited. Admin override and return-fee policy are not implemented.
- V52 backfills DELIVERED_AT for legacy delivered orders from their previous UPDATED_AT value; this is an approximation for historical orders. New delivery and store-pickup completions set DELIVERED_AT explicitly.
- Return quantity is item-level, but exchange/replacement, QC grading, partial acceptance of damaged quantities, and RTO before customer delivery are not implemented.
- Buyer tracking now exposes item-level return requests and return status history after delivery.
- Delivery dashboard exposes available and assigned return pickups, collection proof and seller handover proof. Buyer sees the return-case status and seller refund reference in the tracking panel.
- Pickup and handover use mandatory agent-entered proof/reference values, not OTP or photo uploads. Seller receipt confirmation is a separate authenticated seller action; accepted quantity controls the refund amount.
- COD/UPI refunds are externally executed by the seller. Cash refund evidence or UPI transaction reference is recorded; no platform money movement is implemented.
- Bulk inventory update, stock movement/audit ledger, inventory reservation visibility.
- Downloadable invoices, packing slips, pickup manifests or courier label generation.
- Seller statement export, fee/commission breakdown and settlement reconciliation.
- Durable notification centre and support tickets.
- Net margin, SKU profitability or return-rate analytics.

These require explicit contracts and staging verification before being represented as complete.
- Bulk inventory update, stock movement/audit ledger, inventory reservation visibility.
- Downloadable invoices, packing slips, pickup manifests or courier label generation.
- Seller statement export, fee/commission breakdown and settlement reconciliation.
- Durable notification centre and support tickets.
- Net margin, SKU profitability or return-rate analytics.

These need explicit API/DTO/domain/ownership/transaction contracts, migration and rollback design, and staging Oracle verification before being exposed. In particular, customer pays the seller directly; refunds remain seller-funded and externally executed. The platform records/reconciles the reference only. No aggregator, wallet, escrow, platform fund custody or automatic transfer is introduced.

## Verification and release gates

- TypeScript, frontend regression tests and seller portal production build.
- Backend Maven tests, controller/service authorization tests and security scans.
- Browser E2E for seller role, seller-owned orders, UPI confirmation and refund action visibility.
- Staging Oracle V51/V52 migration rehearsal and synthetic buyer -> seller decision -> delivery claim/pickup/handover -> seller receipt condition/quantity confirmation -> original-mode refund lifecycle, including category override and expired-window rejection.
- Negative tests for cross-seller payment/refund/order access.
- Manual responsive acceptance on iPhone Safari and desktop.
- No production launch claim until staging and deployed seller portal are checked.

## PR #450 scope and historical implementation clarification — 29 November 2026

This document contains a historical seller capability audit and previously implemented backend capability descriptions, including seller return cases and Oracle migrations V51/V52. Those backend capabilities predate/are outside the current PR #450 change set; they must not be attributed to PR #450 or treated as evidence that this PR changes backend APIs, DTOs, schema or migrations. PR #450 is limited to the existing seller web experience, React components/API clients and regression tests. Its PR description and [Seller Experience Implementation Plan](SELLER-EXPERIENCE-IMPLEMENTATION-PLAN.md) are authoritative for current scope and release status.

The older source baseline recorded above differs from the PR #450 baseline. Revalidate historical claims against current main before using this file as a current API or authorization inventory.


## 29 November 2026 — PR #450 mutation recovery follow-up

The seller portal now attempts an authoritative read-back after uncertain failures for seller document correction uploads, shop address updates, store availability changes, product create/update/delete, and discount create/delete. The UI preserves correction/product form input where applicable and instructs the seller to verify the refreshed server state before retrying. Discount validation runs before entering the pending state so invalid input cannot strand the action in a busy state. The selected workspace is retained for the browser tab session; the Add/Edit Product workspace is intentionally not persisted because its unsaved form is not durable.

These are frontend reconciliation safeguards only. They do not provide server-side idempotency, prove that an operation failed or succeeded when read-back also fails, or replace backend ownership/state-transition checks. Manual accessibility, device, performance and seller-pilot gates remain open.


## 29 November 2026 — four-section seller navigation follow-up

The follow-up branch `feat/seller-simple-navigation-notifications-refunds` groups existing seller workspaces into Home, Orders, Products and Store & support. Store settings now have a dedicated workspace for availability and address updates; payment records and seller-funded refund actions are visible in Payments & refunds; physical return/refund cases remain under Orders. Complaints and bargaining chats are grouped under Store & support while retaining their existing separate APIs.

Inventory highlights low-stock and out-of-stock counts as direct filters and labels each product's stock health. Quantity changes continue through the existing product edit flow; no new stock mutation endpoint, movement ledger, bulk inventory API or audit history is implied.

Opt-in browser notifications are delivered only while the seller portal is open: the existing 15-second order poll detects new order IDs and can show a browser notification after explicit permission. This is not background push or a durable notification inbox.

**Not implemented:** pre-fulfilment item-level out-of-stock partial refunds. The current payment refund contract is payment-record scoped and the return-case workflow is post-delivery. A dedicated Orders-domain item/quantity refund contract with recalculation, idempotency, buyer notice/consent, ownership, concurrency and audit evidence is required before a partial refund action can safely be exposed. No platform funds are moved.

This is a frontend-only enhancement using existing API contracts. Exact-head CI, manual accessibility/device checks and seller pilot remain pending; no deployment or database migration is claimed.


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


## 29 November 2026 — PR #453 pre-fulfilment unavailable-item/refund implementation (source in progress)

The earlier section stating this capability was not implemented is superseded by this source update. PR #453 now includes a dedicated Orders-domain adjustment model; it does not reuse the post-delivery physical return workflow or the payment-record refund API.

- Seller orders are sorted with `ACCEPTED_BY_SELLER` at the top. The View order disclosure shows the order item snapshot and permits unavailable quantity entry per item.
- Seller can submit one or more item/quantity exceptions without buyer approval. The server requires an approved owning seller and an accepted, not-yet-dispatched order.
- For unpaid orders, the order payable is recalculated and no refund is created. For paid orders, a buyer refund destination is required before the seller can execute an external refund.
- Supported destinations: UPI ID, GPay-linked mobile number and bank account (holder, account number and IFSC). Bank/UPI details are AES-GCM encrypted at rest. List responses are masked; the seller must explicitly reveal details, and the reveal is audited.
- Seller executes the refund outside KuraliUpdates, starts the refund attempt in the portal, then records the actual reference. If the transfer failed, the seller must confirm no transfer occurred before the case returns to ready.
- Partial unavailable items preserve the delivery fee. When all order items are unavailable, the delivery fee is also removed/refunded and the order is cancelled.
- Buyer tracking exposes unavailable quantities, adjusted payable, refund amount and status, and allows the buyer to submit missing refund details. Buyer approval is not required.
- V61 creates adjustment batch, item and event tables. Buyer notices are queued in the existing notice outbox; this does not imply provider delivery.
- Existing admin refunds or legacy payment-record refunds block this new workflow to prevent overlap. Idempotency, order/item locks, cumulative quantity checks and unique refund references are enforced in source.

**Not yet verified:** exact-head CI, Oracle V61 migration, transactional Oracle locking/rollback, full end-to-end buyer/seller refund journey, two-seller authorization matrix, external bank/UPI reconciliation, accessibility/device tests, seller pilot and deployment. Seller-reported completion is not independently verified by KuraliUpdates. No funds are moved by the platform.


### 29 November 2026 — refund overlap and return-quantity safeguards

The unavailable-item workflow is now guarded against the pre-existing full-payment refund workflow in both directions. Buyer whole-payment refund requests and seller whole-payment refund initiation lock the order and reject when an item-level adjustment already has a positive refund amount. Conversely, creating a pre-fulfilment adjustment rejects an active/processed legacy seller refund or admin refund.

Post-delivery physical return requests and buyer return eligibility subtract quantities already marked unavailable and previously returned. Return value applies the original order-level bill/coupon discount factor, avoiding a refund calculated from the undiscounted line total.

Exact-head automated verification on `a62f04171959f3cadf22c5e4c478a8c6f6c20ca8`: frontend pass; backend 490/490; staging smoke 8/8; browser E2E 5 passed/7 skipped (OTP suppression/capture not confirmed); dependency, CodeQL Java/Kotlin + JS/TS, ZAP, Docker exclusion, complexity, source-size/duplication and synthetic-session preflight passed. Oracle V61 and full transactional staging journey remain unverified.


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


## Seller form label pass — 30 November 2026

All editable seller-facing form controls now have persistent visible labels rather than relying on placeholders. Product add/edit fields identify product name, category, pack size/unit, MRP, selling price, extra discount, available stock, image URL and description. Stock includes inline guidance explaining that it is the physical quantity currently available to sell, that zero is valid and means buyers see the product as out of stock, and which pack unit the entered count represents. Bill discount fields and manual purchase-bill line fields also have visible labels. Existing labelled controls for orders, unavailable quantities/refunds, returns, complaints, UPI destination, address and inventory filters are retained. No API, backend, database, migration, payment or stock mutation semantics changed.
