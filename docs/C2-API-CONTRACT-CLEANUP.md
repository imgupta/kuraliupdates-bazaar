# C2 — API surface and contract cleanup

**Workstream:** Initial-codebase cleanup C1–C4  
**Branch:** `cleanup/c2-api-contract-service-boundaries`  
**Base:** `main` at C1 merge commit `773345f2d81f01cd1de01842814b25662f24355a`  
**Status:** In progress. This document records completed, testable slices; it does not mark C2 complete.

## Scope

1. Consolidate duplicate or inconsistent API routes only after proving all UI, E2E, operational and external consumers.
2. Reconcile request/response DTOs and frontend callers against controller serializers and validation.
3. Align route-level authentication, role and resource-ownership checks without weakening existing controls.
4. Move SQL, persistence orchestration and business validation out of controllers into services/repositories.
5. Keep `docs/API.md` and generated OpenAPI behavior aligned with the actual controller contract.

## Protected boundaries

- Preserve all current buyer, seller, delivery, Daily Help and admin capabilities.
- Preserve HttpOnly sessions, CSRF, OTP/MFA, role isolation and ownership checks.
- Preserve immutable financial snapshots, append-only ledgers/adjustments, idempotency and transactional/locking behavior.
- Do not remove C3 identity, bearer-bridge, legacy-data, schema or historical-record compatibility in C2.
- Do not alter Flyway migrations, schema baseline, secrets, provider configuration or deployed environments.

## Implemented C2 slices

### C2-001 — Seller commercial terms persistence boundary

- Moved seller commercial-term input validation, seller existence check, effective-date defaulting, and Oracle MERGE persistence from `AdminSellerCommercialController` into `SellerCommercialTermsService`.
- Kept the HTTP route `PUT /admin/sellers/{sellerId}/commercial-terms`, request field names, response fields, administrator authorization and database semantics unchanged.
- Added service tests for normalized valid terms, invalid pricing models/rates, required positive subscription/hybrid amounts, and missing sellers.
- Expanded `docs/API.md` with the request contract, validation behavior and unchanged-wire-contract statement.
- No frontend caller change is required because the route and wire payload are unchanged.


### C2-002 — Admin seller billing proof read boundary

- Moved top-up existence checks, proof metadata listing, top-up/proof-scoped retrieval and BLOB extraction into `SellerBillingProofService`.
- Kept explicit `ROLE_ADMIN` authorization and HTTP download headers in `AdminSellerBillingProofController`.
- Preserved both existing endpoint paths, metadata response fields, media type, sanitized attachment filename and `no-store` response policy.
- Added service tests for metadata-only listing, missing top-up, top-up/proof scoping and byte retrieval.
- Added the service test to the focused Maven CI regression set and documented both endpoints in `docs/API.md`.

### C2-003 — Admin diagnostics read boundary

- Moved database/schema status, signed-in administrator account presence, allowlisted table counts and Flyway history reads into `AdminDiagnosticsService`.
- Kept `GET /admin/diagnostics`, its dynamic response keys and the existing `/admin/**` security boundary unchanged.
- Preserved best-effort degradation behavior: database and migration failures remain represented in response status fields, and individual table-count failures remain isolated.
- Added focused service tests for healthy diagnostics, database/history degradation, and individual table-count failures.
- Added the service test to the focused Maven CI regression set and documented the endpoint response in `docs/API.md`.

### C2-004 — Seller application review service boundary (implemented; validation pending)

- Moved audit reads, administrator assignment validation and persistence, document review validation and persistence, audit writes, and quarantined-document download reads into `SellerApplicationReviewService`.
- Preserved the four existing admin routes, request/response fields, active-admin assignment requirement, application/document scoping, clean-scan verification/download gate, rejection reason validation and download headers.
- Made assignment and document-review changes transactional so the data update and audit event commit or roll back together.
- Added focused service tests for inactive administrator assignment, quarantined-document verification, missing rejection reason and document/application scoping.
- Added the service test to the focused Maven CI regression set.

## C2 completion criteria

- [ ] Every controller operation is joined to its frontend, E2E, operational and scheduled-job consumers.
- [ ] Each route has explicit authentication mode, role, ownership rule, request/response DTO and validation evidence.
- [ ] Duplicate route candidates are consolidated only where behavior and callers are proven equivalent.
- [ ] Controller SQL/business orchestration is moved to services/repositories with focused tests.
- [ ] Frontend API callers and shared DTOs use one canonical contract per capability.
- [ ] `docs/API.md` and generated OpenAPI match source; no undocumented or stale routes remain.
- [ ] Exact-head frontend, backend, security, E2E and documentation CI gates pass.

## Current limitations

- The C1 inventory is a source annotation manifest and controller-level crosswalk, not a runtime route registry or method-level authorization proof.
- The 289 operations still require per-operation contract and caller joins.
- The C2-001 change intentionally does not claim that the broader C2 criteria are complete.
