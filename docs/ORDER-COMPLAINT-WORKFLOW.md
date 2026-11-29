# Order complaint workflow foundation

This change extends the existing `ORDER_ISSUES` workflow without introducing a second returns/refunds system.

## Delivered in this change
- Persisted first-response target (1 hour) and Admin escalation target (3 hours) on each complaint. Existing records receive backfilled timestamps.
- Complaint priority, seller response, response timestamp, resolution metadata and escalation timestamp columns.
- Append-only complaint audit and conversation-message tables.
- Buyer complaint-history API: `GET /api/v1/buyers/orders/issues`.
- Seller complaint inbox API: `GET /api/v1/sellers/me/complaints`.
- Seller response API: `POST /api/v1/sellers/me/complaints/{issueId}/response`; seller ownership is checked against the order before updating.
- Seller portal complaint workspace with response-due timestamps and response submission.
- Existing Admin order-issue list/status endpoints remain the source of Admin review; resolving/closing records stamps resolution time and actor.

## Important release boundary
The persisted due times are data, not proof that an SLA worker has run. This PR does **not** yet include a durable scheduled escalation/outbox worker, reminders, evidence upload/private object storage, item-level complaint capture, customer conversation UI, Admin dispute workspace enhancements, five-open-complaint seller suspension/reactivation, or the separate manual-suspension guard. Those are required before describing the entire production complaint policy as complete. Do not enable a five-complaint suspension policy based only on this schema/API foundation.

Refunds and physical returns continue to use the existing seller return/refund lifecycle. A complaint response is not a refund execution, and a seller-entered refund reference must not be represented as platform-verified payment completion.

## Verification
Run the backend Maven verification suite and frontend lint/build plus registered regression tests on the PR. Apply Flyway migration V50 in a non-production environment and verify the Oracle DDL before release.
