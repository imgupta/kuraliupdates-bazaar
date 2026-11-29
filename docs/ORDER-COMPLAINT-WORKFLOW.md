# Order complaint workflow

This document describes the delivered complaint workflow foundation, its operational behaviour, and the remaining production-release requirements. It extends the existing `ORDER_ISSUES` and seller-direct payment lifecycle; it does not create a second returns/refunds system.

## Delivered in PR #446

### Data and audit
- Flyway V50 adds complaint priority, seller response and response timestamp, first-response and escalation deadlines, escalation/resolution metadata, conversation messages, and append-only audit records.
- Flyway V51 adds a complaint-specific seller suspension flag and reason/timestamp. It is separate from seller approval and manual seller status.
- Flyway V52 adds an idempotency marker for the first-response reminder.
- Existing complaints receive backfilled one-hour response and three-hour escalation deadlines.
- Complaint status changes and seller responses are audited.

### Buyer experience
- Dedicated Help & Support screen to submit a complaint and view complaint history, status, and seller response.
- Buyer history API: `GET /api/v1/buyers/orders/issues`.
- Complaint creation uses the existing order issue workflow and order ownership checks.

### Seller experience
- Seller complaint inbox: `GET /api/v1/sellers/me/complaints`.
- Seller response endpoint: `POST /api/v1/sellers/me/complaints/{issueId}/response`.
- Seller ownership is validated against the order before a response is accepted.
- Seller portal shows complaint records, response deadlines, escalation state, and response submission.

### Admin experience
- Admin Complaints & Disputes tab supports status filtering, complaint inspection, SLA/escalation visibility, and audited resolve/close actions.
- Admin resolution remains the authority for final resolution. A seller response or rejection alone does not close a disputed complaint.

### SLA and seller eligibility
- First-response target: 1 hour after complaint submission.
- Admin escalation target: 3 hours after complaint submission.
- The scheduled SLA processor is enabled on the Spring Boot application via `@EnableScheduling`; it polls at the configured interval (`kurali.complaints.sla-poll-ms`, default 60 seconds).
- Atomic database claims and persisted timestamps prevent repeat reminder/escalation records when multiple application instances process the same deadline.
- Current SLA processing persists portal-visible system messages and audit events. It does **not** deliver email, SMS, or push notifications.
- The global unresolved-complaint suspension threshold is admin-configurable (1–50) and defaults to five. It is stored in `KU_COMPLIANCE_CONFIG` as `SELLER_COMPLAINT_SUSPENSION_THRESHOLD`.
- The seller warning appears one complaint below the currently configured threshold. Reaching the threshold sets the complaint-specific seller suspension flag.
- The unresolved count is across the seller's orders. Seller checkout checks the suspension flag server-side while locking the seller row.
- Admins can update the threshold from Admin → Complaints & disputes. Every change records the previous/new value, admin identity and timestamp in `SELLER_COMPLAINT_POLICY_AUDIT`; existing sellers are recalculated in the same transaction.
- Resolving/closing a complaint recalculates the unresolved count and clears complaint suspension below the configured threshold. This does not clear a separate manual seller suspension or change seller approval status.
- Flyway V62 seeds the default threshold and creates the policy audit table. Apply V62 to non-production Oracle before enabling the new admin setting.
- Existing orders and complaint handling remain available while new checkout is blocked.

### Refund and return boundary
Physical returns and refunds continue through the existing seller-direct returns/refunds lifecycle. Complaint resolution does not itself execute a refund. A seller-entered refund reference must not be represented as platform-verified payment completion.

## Remaining implementation before full production sign-off

The following items are **not delivered** by this PR and must not be represented as complete:

1. **Buyer complaint detail:** select seller sub-order and individual item(s), quantity, category-specific eligibility validation, and desired resolution.
2. **Evidence:** private image upload, object storage, signed/short-lived access URLs, MIME/type and size validation, malware scanning integration, and buyer/seller/Admin access-control tests.
3. **Conversation:** buyer follow-up messages and a complete two-way thread UI; the current buyer view shows seller response but does not provide a full message thread.
4. **Tracking navigation:** open Help & Support from order tracking with order/sub-order context and preserve the unsent draft when navigating back.
5. **Admin operations:** assignment, internal notes, priority editing, richer status/event timeline, and separate manual safety/compliance suspension controls.
6. **Notifications:** durable notification outbox and delivery/retry for customer/seller email, SMS, and/or push; verify delivery and deduplication.
7. **Policy:** implement category-specific reporting windows and urgent food-safety escalation/override rules in the API, not only in UI copy.
8. **Automated verification:** focused backend tests for complaint ownership, SLA deadline claims, seller suspension threshold, multi-instance processing, and checkout-versus-suspension concurrency; frontend tests for buyer/seller/Admin workflows.
9. **Oracle verification:** apply V50–V52 to a non-production Oracle database, verify DDL and indexes, run migration/rollback-readiness checks, and validate the application against that schema.

## Verification and release checklist

- CI on PR #446 previously reported 472 passing backend tests and one failing test in `OrderServiceTest.multiSellerCheckoutEnforcesConfiguredSellerLimitBeforeCreatingOrders`. The failure was caused by the new complaint-suspension database lookup receiving an unstubbed result in the unit test; the test now explicitly stubs an active (not suspended) seller row. Re-run the complete backend suite and all required CI checks after this change.
- Frontend checks and browser E2E passed on the earlier PR head; they must be rerun against the latest head.
- CodeQL and security scan workflows passed on the earlier PR head; rerun after final code changes.
- Apply Flyway V50, V51, and V52 to a non-production Oracle environment and verify them before production release.
- Confirm production object-storage, malware-scanning, notification-provider, retention, and access-control configuration before enabling evidence or external notifications.
- Obtain legal/product approval for customer complaint policy, seller SLA/terms, and grievance escalation details.

## Current release decision

**Not production-complete.** PR #446 contains the foundation listed above, but the remaining requirements in this document are release blockers for the full originally agreed support experience. Do not merge or deploy on the basis of the partial workflow alone; merge only after the latest required CI checks pass and the agreed release gates are satisfied.
