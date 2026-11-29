# Order complaint workflow foundation

This change extends the existing `ORDER_ISSUES` workflow without introducing a second returns/refunds system.

## Delivered in this change
- Persisted first-response target (1 hour) and Admin escalation target (3 hours) on each complaint. Existing records receive backfilled timestamps.
- Complaint priority, seller response, response timestamp, resolution metadata and escalation timestamp columns.
- Append-only complaint audit and conversation-message tables.
- Buyer complaint-history API: `GET /api/v1/buyers/orders/issues`.
- Seller complaint inbox API: `GET /api/v1/sellers/me/complaints`.
- Seller response API: `POST /api/v1/sellers/me/complaints/{issueId}/response`; seller ownership is checked against the order before updating.
- Seller portal complaint inbox with response-due timestamps and response submission.
- Dedicated buyer Help & Support screen with complaint submission, status history and seller response display.
- Admin complaints dashboard with status filtering, SLA fields, escalation visibility and audited resolution actions.
- Durable Oracle-polled SLA worker: one-hour reminder marker and three-hour Admin escalation marker/message/audit, guarded by atomic update claims for multi-instance idempotency.
- Five-or-more unresolved complaints set a distinct complaint-suspension flag. The checkout path locks the seller row and rejects new orders while that flag is active. Admin resolution recalculates the count and clears complaint suspension below five; manual seller approval/status is not auto-overridden.
- Existing Admin order-issue status endpoint remains the final resolution authority; resolving/closing records stamps resolution time and actor.

## Important release boundary
The persisted due times are data, not proof that an SLA worker has run. This PR still does **not** include delivery of reminders/escalations through the customer/seller notification channels (the durable system messages are persisted for portal visibility/audit), item-level complaint capture, evidence upload/private object storage, draft-preserving tracking-to-help navigation, full two-way conversation UI, Admin internal notes/assignment/priority controls, or dedicated manual-suspension management UI. These remain required before describing every originally agreed support capability as complete.

Refunds and physical returns continue to use the existing seller return/refund lifecycle. A complaint response is not a refund execution, and a seller-entered refund reference must not be represented as platform-verified payment completion.

## Verification
Run the backend Maven verification suite and frontend lint/build plus registered regression tests on the PR. Apply Flyway migration V50 in a non-production environment and verify the Oracle DDL before release.
