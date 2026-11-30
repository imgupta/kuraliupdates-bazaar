# Buyer launch readiness audit

**Baseline:** `main` at `d45ad37404bc475718f3cbb063a778ed06ed0350` (PR #475 merge)  
**Assessment date:** 1 December 2026  
**Disposition:** NOT APPROVED FOR PUBLIC BUYER LAUNCH

This audit separates source implementation and automated checks from hosted staging/production evidence and external approvals. A passing unit test, Vercel deployment status or read-only smoke check is not proof of a successful customer transaction.

## Buyer experience present in current source

The current functional reference documents buyer registration/sign-in, profile and saved addresses, local product discovery/search, seller comparison, cart and seller-grouped/multi-seller checkout, bargaining with server-validated accepted offers, seller-direct COD/UPI payment status, buyer orders and tracking, issue reporting, returns/refund status, and Daily Help discovery and booking.

Current source also documents that seller-direct product payments are not collected or settled by KU, seller-executed refunds are recorded but not independently bank-verified, and delivery handover OTP must not appear in general order views.

Known limitations and verification boundaries:
- Source documentation is not evidence that every journey works on the currently deployed host.
- Favourites/saved lists and recently viewed features are client-local where implemented; do not assume cross-device synchronization.
- Seller-entered UTR/refund references are not independent bank settlement proof.
- Historical orders without an immutable financial snapshot must not be recalculated from current rules.
- Draft tax/fee configuration is not approval or activation.

## Evidence status

| Area | Evidence currently available in this audit | Status |
|---|---|---|
| Buyer route and functional reference | Current route and Buyer/Daily Help documentation | SOURCE-DOCUMENTED |
| Buyer checkout and seller-direct fund flow | Current end-to-end and financial commerce documentation | SOURCE-DOCUMENTED |
| Frontend TypeScript/build | Must be tied to an exact current PR/main SHA | NOT VERIFIED HERE |
| Backend tests | Must be tied to an exact current PR/main SHA | NOT VERIFIED HERE |
| Authenticated Buyer/Seller transactional E2E | No current post-merge run evidence attached to this audit | NOT VERIFIED |
| Oracle multi-session checkout/idempotency/stock rollback | No isolated current-schema concurrency evidence attached | NOT VERIFIED |
| Full endpoint × role × owner IDOR matrix | Formal security evidence and complete endpoint coverage required | OPEN |
| Trusted proxy chain/IP rate limiting | Exact provider-to-backend peer chain and trusted CIDRs require verification | OPEN |
| Five-role session/MFA/CSRF/handoff | Complete deployed-host acceptance evidence required | NOT VERIFIED |
| Backup/restore and migration recovery | Isolated restore and forward-recovery evidence required | OPEN |
| DTO/data exposure and sensitive-read audit | Complete response inventory and authorization evidence required | OPEN |
| Authenticated DAST and CSP enforcement | Current post-deploy security evidence required | NOT VERIFIED |
| Privacy rights, retention and deletion propagation | Operational procedures and backup-expiry evidence required | OPEN |
| Seller document lifecycle | Full isolated upload/correction/quarantine/retention E2E required | NOT VERIFIED |
| Notification outbox delivery/dead-letter | Provider delivery and retry evidence required | NOT VERIFIED |
| Seller-funded refund reconciliation | Reconciliation evidence required; seller remains refund funder | NOT VERIFIED |
| Load/capacity/alerts/recovery objectives | Production-like load and operations evidence required | NOT VERIFIED |
| India-only hosting/data residency | Provider evidence for all relevant resources and data flows required | BLOCKING |
| Indian legal/tax/payment/marketplace/labour review | Qualified counsel/CA/CS and owner sign-off required | BLOCKING |

## P0 — before any live customer order

1. Execute V48/V49/V50 on a disposable isolated Oracle schema using the exact backend artifact; capture migration history, schema validation and forward-recovery evidence.
2. Execute Oracle multi-session checkout/idempotency/stock rollback tests for synthetic single- and multi-seller COD/UPI journeys, cancellation, stock contention, duplicate requests and transaction recovery.
3. Complete the Full endpoint × role × owner IDOR matrix. Verify Buyer, Seller, Delivery, Daily Help and Admin ownership on each sensitive read and mutation.
4. Verify the Trusted proxy chain/IP rate limiting from provider-to-backend network evidence; prove spoofed forwarding headers cannot bypass limits.
5. Complete five-role session, MFA, CSRF, role switching and handoff acceptance against the intended hosted environment.
6. Complete isolated Backup/restore and migration recovery rehearsal.
7. Review sensitive DTO exposure, document access, OTP visibility, audit logging and deletion/retention behavior.
8. Obtain security, DBA and business-owner release approval after reviewing exact evidence.

## P1 — before broad public rollout

1. Complete post-deploy authenticated DAST and review all findings.
2. Collect CSP reports and complete a staged enforcement plan.
3. Operationalize privacy rights, retention/deletion, OTP/session purge and backup expiry.
4. Complete seller document access/correction/resubmission/quarantine/retention/deletion audit.
5. Demonstrate notification outbox delivery, retries, dead-letter alerting and seller-funded refund reconciliation.
6. Complete load/capacity testing, alerting, on-call and incident response rehearsal.
7. Verify buyer/seller support, grievance, cancellation and refund procedures with responsible operators.

## External launch approvals (cannot be established by a code PR)

- Verify actual regions for compute, Oracle, backups, object/document storage, CDN, logs, email/SMS, analytics, support and disaster recovery. Production target is India; retain provider evidence for every relevant resource and flow.
- Obtain qualified Indian counsel/CA/CS review of entity and marketplace contracts, grievance process, seller-direct payments/refunds, GST/TCS, FSSAI/Legal Metrology, labour/gig-worker/insurance and Punjab applicability.
- Approve privacy notices, processing purposes, rights, children/minor controls and processor contracts as applicable.
- Confirm seller onboarding, seller disclosures, grievance/contact operations, customer support staffing and refund reconciliation procedures.
- Obtain explicit owner approval for the public-launch decision after all blocking evidence and external approvals are reviewed.

## Controlled pilot

Only after P0 gates and external approvals are signed off: start with invited buyers and a small number of verified Kurali sellers; use low order limits and daily reconciliation; monitor checkout failures, duplicates, stock/payment mismatch, unpaid dispatch attempts, delivery, refund aging, support and API/Oracle health; expand only after a documented pilot review. Never use real buyer funds to test unverified payment paths.

## Evidence handling

Record exact commit SHA, deployment IDs, workflow run IDs, environment, synthetic identity class, test time, result and cleanup outcome. Never include OTPs, tokens, credentials, UPI secrets, private seller documents or raw personal data. A skipped or unavailable test is NOT VERIFIED, not passed.

**Final decision:** Buyer source functionality is documented, but KuraliUpdates is NOT cleared for public launch by this audit.
