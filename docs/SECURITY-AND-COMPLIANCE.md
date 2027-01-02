# Security, privacy and compliance — current controls and boundaries

## Authentication and authorization

- Browser authentication uses Secure, HttpOnly, host-only session cookies and double-submit CSRF.
- Backend resolves user, role and record ownership from the authenticated session. Client route guards are not security controls.
- Seller, buyer, delivery agent and Daily Help professional operations must enforce ownership at the service/API boundary.
- Admin endpoints require admin role and, for sensitive actions, applicable permission/step-up/MFA checks.
- The administrative `PUT /seller-service-area` requires the admin role and a fresh session-bound MFA step-up even though the URL is outside `/admin/**`; the registration wizard's `GET /seller-service-area` remains public. Missing or stale step-up returns 403 with `ADMIN_MFA_REQUIRED`.
- The MFA filter is always installed exactly once in the Spring Security chain after session authentication. A missing MFA verifier fails closed; conditional bean discovery cannot silently reduce protected administrator operations to role-only authorization.
- OTPs are six-digit, short-lived, hashed at rest, single-use, attempt-limited and rate/cooldown protected. Never log or expose OTPs, session tokens or CSRF secrets.

## Input validation and trust boundaries

- Frontend validation is for user experience only; all identity, role, ownership, state, price, stock, route, time-window, upload and financial rules must be rechecked by the backend.
- Typed DTO constraints apply only where controller methods invoke Bean Validation (for example with `@Valid`). Dynamic-map payloads require explicit controller/service validation and must not be assumed to have equivalent schema guarantees.
- Upload controls enforce file type, size, signature and malware scanning on the server; HTML `accept` values are not security checks.
- Detailed field-level UI/backend validation and observed mismatches are maintained in [Validation Reference](VALIDATION-REFERENCE.md).

## Private document handling

Seller compliance documents and purchase invoices are private seller-owned records. Upload processing validates allowlisted type, content signature and size. V57 defaults scanning on. With scanning enabled, missing scanner configuration, timeout or an indeterminate result blocks release. The zINSTREAM client requires a NUL-terminated reply of at most 1024 payload bytes and accepts only the exact `stream: OK` payload as clean. Failed seller document scans remain inaccessible pending successful rescan. The existing administrative opt-out permits access to NOT_SCANNED seller documents while disabled. Keep scanning enabled for real documents and verify the effective configuration and authenticated scanner transport before intake. Only authorized seller/admin endpoints can list, review or download documents. OCR output is untrusted and requires seller review before inventory changes.

## Data and financial boundaries

- Grocery product funds move directly from buyer to seller; KU does not hold or settle them.
- Seller-reported external payment/refund references are evidence recorded by KU, not independently verified bank settlement.
- Financial snapshots are immutable; corrections are linked and append-only.
- Product GST and KU revenue/tax components are separate. Draft tax configuration is not legal approval or active tax treatment.
- Privacy request tracking and notice acknowledgements do not themselves complete export, correction, erasure or withdrawal; fulfilment requires an operational workflow and evidence.

## Infrastructure controls

- Vercel serves the web app and rewrites `/api/v1` to Render.
- Render secrets hold Oracle credentials, session signing secret and external provider keys. Do not put backend keys in browser bundles.
- Oracle uses TLS-authenticated JDBC connectivity. Hosting region, backup location, provider processing region, retention and subprocessor terms must be verified from provider/account evidence; source code alone cannot establish them.
- Vercel CSP is report-only in the current config. Trusted proxy CIDRs must not be populated until the actual proxy chain is verified.

## Operational requirements

- Keep secrets out of Git and logs; rotate credentials through approved provider procedures.
- Keep health/readiness checks read-only.
- Run mutating E2E only against a verified staging database with synthetic, run-scoped fixtures and cleanup.
- Do not claim email delivery, OCR accuracy, malware scan availability, backup/restore, legal compliance or production readiness based solely on code or CI.
- Admin mutation audit and MFA protect sensitive platform operations; verify the exact endpoint permission and step-up requirement for each operation.

## Legal/compliance boundary

This document describes technical controls, not legal advice or statutory certification. Age, GST, FSSAI, DPDP, marketplace, consumer protection, tax invoice and data residency obligations require current legal/accounting review and provider evidence before production launch.
