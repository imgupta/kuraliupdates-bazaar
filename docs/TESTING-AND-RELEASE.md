# Testing and release — current operating procedure

## Local quality gates

```bash
npm run lint
npm run build
cd backend-java-spring && mvn clean verify
```

Run focused frontend regression tests for the changed domain and the relevant backend unit/integration tests. Check TypeScript/build and backend Maven verification before requesting review.

For C1 cleanup changes, also run `bun run quality:cleanup`, `node --test tests/cleanupInventoryAudit.test.mjs`, `bun run quality:cleanup:static` and `node --test tests/cleanupStaticInventory.test.mjs`. The first pair guards the controller route manifest and consumer crosswalk; the second pair reports TypeScript `any`, comment markers, direct dependency imports, exported declarations and source configuration references. Static absence is a review lead, not permission to delete a dependency or export.

## CI expectations

CI may run frontend lint/type checks/build, backend Maven tests, Playwright browser tests, CodeQL, dependency scanning, OWASP ZAP, Docker/source audits and documentation checks. A skipped job is not a pass. Review exact-head results for the PR being merged.

## Deployment verification

1. Confirm Vercel frontend deployment(s) for the intended SHA.
2. Confirm Render image build, rollout LIVE and deployed backend SHA.
3. Confirm `/api/v1/health/live` and `/api/v1/health/ready`.
4. Inspect sanitized Render startup logs for Oracle connection and Flyway outcome.
5. Confirm provider configuration separately when testing email OTP, SMS OTP, OCR or ClamAV.

Vercel READY does not prove backend readiness. Render LIVE does not prove database readiness. CI does not prove live OTP delivery, OCR accuracy, external refund settlement or legal approval.

## Staging safety

- Owner-designated hosted environment is shared staging.
- Verify Oracle target/schema identity before any mutating test.
- Use dedicated synthetic identities and run-scoped fixtures.
- Shared health/smoke tests must be read-only.
- Cleanup must be scoped to the current run ID; never use broad table deletion or unverified reset scripts.
- Do not run destructive tests against customer data or an assumed production database.

## Core functional regression journeys

- Buyer: OTP sign-in, address, product search, cart, seller-direct checkout, order status, issue/return.
- Seller: OTP onboarding, draft resume, document upload and malware scan, admin approval, catalogue, order/payment decisions, complaint/return, invoice OCR/manual review and financial statement.
- Delivery: availability, job claim, assignment ownership, pickup, delivery OTP, completion and tracking.
- Daily Help: service discovery, slot reservation, start OTP, completion OTP and authorized override.
- Admin: seller CRM/document review, seller activation, complaint threshold/suspension, order operations, reconciliation/statements, refund/credit notes, privacy/compliance and MFA.

## Evidence discipline

Record the exact tested SHA, environment, provider configuration state, passed/failed/skipped counts and whether Oracle-backed transactions actually ran. Do not convert source inspection, unit tests, CI success or a deployment badge into a claim that an end-to-end hosted journey passed.
