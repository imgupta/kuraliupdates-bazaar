# Revenue-flow UX verification report

**PR:** [#458](https://github.com/imgupta/kuraliupdates-bazaar/pull/458)  
**Branch:** `feature/seller-revenue-billing`  
**Verified code SHA:** `4d0b48bf1da08925d2472a13ee80f0ea2fc3af5b`  
**CI run:** [KuraliUpdates CI and E2E #46393420167](https://github.com/imgupta/kuraliupdates-bazaar/actions/runs/46393420167)  
**Verified:** 30 November 2026

## 1. Delivered

| Revenue step | Before | After |
|---|---|---|
| Buyer cart / checkout | Delivery threshold prompt was prominent above the cart; item, discount, coupon and delivery rows were split across a dense panel. | Threshold is neutral information below the payable summary; coupon is labelled optional; total remains itemized; checkout uses “Total payable”; common cart/checkout controls meet the 44px minimum target in source. |
| Seller-direct UPI after order | Payment panel could render nothing while loading or for an empty/404 payment record; read errors had no explicit retry. | Explicit loading, empty/not-applicable, read-error/retry, awaiting seller confirmation and confirmed states. UPI intent, UTR submission and seller refund calls remain unchanged. |
| Seller billing | Seven metrics had equal prominence; billing page combined data loading, parsing, mutations and dense inline presentation. | “Amount due” and “Available prepaid credit” lead; supporting balances are grouped; charge, top-up and invoice history are separate; typed action module replaces `any` in the workspace; invoice PDF failure retries the same invoice. |
| Seller product listing | Product fields were presented as one long form. | Product details, selling price and stock are grouped; a read-only customer price preview uses the same rounded display-price expression as the buyer product card; existing payload and validation remain. |
| Daily Help booking | Existing rate × duration estimate was present; several booking controls were smaller than 44px and service-catalogue failure had no retry button. | Estimate explicitly says booking confirmation does not take an online payment; controls are larger; catalogue retry is available. Existing availability, rate, duration, booking payload and server revalidation remain. |

## 2. Scope and behavior verification

- No payment method, UPI intent URI, UTR validation, seller payee, payment status transition, refund action, COD behavior or payment API contract was changed.
- No pricing, discount, coupon, delivery fee, commission, subscription, tax, booking rate, estimated-total or payout calculation was changed.
- No order state machine, stock lock, OTP, authentication, admin MFA, role authorization, controller, service, repository, backend API or CSP/security-header change was made in this UX phase.
- No new dependency or analytics SDK/infrastructure was added.
- No Flyway migration was edited or added by this UX phase.
- No staging/production migration or deployment was run. Browser E2E and smoke checks were read-only; transactional test scenarios remained skipped.

## 3. Test and CI results (exact SHA)

**Code SHA:** `4d0b48bf1da08925d2472a13ee80f0ea2fc3af5b`

| Workflow / job | Run | Result |
|---|---:|---|
| Frontend checks | #46393420167 | PASS |
| Backend tests | #46393420167 | PASS |
| Browser E2E and read-only smoke checks | #46393420167 | PASS |
| Security scans — Java CodeQL, JS/TS CodeQL, dependency scan, OWASP ZAP staging baseline | #46393420216 | PASS (all four jobs) |
| Backend Docker image security gate — source size, wallet/fixture exclusion, complexity report | #46393420159 | PASS (all three jobs) |

The frontend job executed all new test steps:
- Buyer revenue UX presentation regression tests — 4 tests.
- Buyer seller-payment panel action tests — 6 tests.
- Seller billing UX action tests — 7 tests.
- Seller product form UX tests — 5 tests.
- Daily Help revenue UX tests — 3 tests.
- Revenue UX guard mutation checks — 3 mutations, all detected.

Existing seller experience regression tests were updated only for the two intentional label changes (“Your selling price” → “Your store price”; “Available stock quantity” → “Quantity available”).

**Local validation:** not run locally; no local checkout was available. TypeScript checks, portal builds, Node tests and full workflow verification were observed in CI at the exact code SHA above.

## 4. Mutation checks

All three new/extracted error guards were removed individually in a scratch copy. Each removal caused its named test to fail:

| Guard removed in scratch copy | Test that failed | Result |
|---|---|---|
| 404-to-empty normalization in buyer seller-payment read action | “a 404 remains a non-error empty payment state and does not call another endpoint” | Detected |
| Non-2xx response guard in seller billing JSON action | “seller billing read action propagates an API failure for the UI retry state” | Detected |
| Non-2xx guard in seller invoice PDF download | “invoice download action returns a PDF blob and reports a failed download” | Detected |

CI output: “Revenue UX mutation checks passed: all 3 removed guards caused their named tests to fail.”

Existing seller product validation guards were not edited; source-contract tests continue to assert title/price/discount/stock and approval checks.

## 5. Browser E2E comparison by spec name

**Baseline:** run #46389088381, head `026101ffb33e373e392c352d8c03f2ee7134e65d` (before UX changes).  
**Current:** run #46393420167, head `4d0b48bf1da08925d2472a13ee80f0ea2fc3af5b`.

| Status | Baseline | Current |
|---|---:|---:|
| Passed | 5 | 5 |
| Failed | 0 | 0 |
| Skipped — not exercised | 7 | 7 |
| Total | 12 | 12 |

All 12 spec names and outcomes are identical between baseline and current. The seven skipped specs (not exercised) are:

1. `login.spec.ts` — one authenticated multi-role account switches portals without another login.
2. `order-daily-help-lifecycle.spec.ts` — order: buyer checkout → seller fulfilment → delivery claim and OTP → cross-role reconciliation.
3. `order-daily-help-lifecycle.spec.ts` — buyer and seller cancellation restore stock once and preserve cancelled COD state.
4. `order-daily-help-lifecycle.spec.ts` — Daily Help: buyer books synthetic slot → professional starts with OTP → completes → history reconciles.
5. `order-daily-help-lifecycle.spec.ts` — multi-seller checkout failure rolls back the earlier seller order and stock.
6. `order-daily-help-lifecycle.spec.ts` — concurrent checkout cannot oversell the last synthetic stock.
7. `order-daily-help-lifecycle.spec.ts` — admin approval queues require fresh MFA step-up; buyer and seller sessions cannot access.

The workflow reports that authenticated OTP scenarios remain skipped because staging email suppression/capture is not confirmed. These seven scenarios are not passes.

The read-only API smoke check reported 8 passed and 0 failed (liveness, database readiness and anonymous-access guards). Catalogue and availability probes were intentionally skipped.

## 6. Bundle / performance measurements

Compared the CI Vite production build at baseline SHA `026101ffb33e373e392c352d8c03f2ee7134e65d` with current SHA `4d0b48bf1da08925d2472a13ee80f0ea2fc3af5b`. Values below are the emitted Vite asset sizes; gzip is the build's reported gzip size.

| Emitted asset | Baseline | Current | Delta |
|---|---:|---:|---:|
| Shared buyer JS chunk | 128.56 kB / 32.04 kB gzip | 128.74 kB / 32.01 kB gzip | +0.18 kB / −0.03 kB gzip |
| Order tracking JS chunk | 47.01 kB / 12.05 kB gzip | 48.98 kB / 12.46 kB gzip | +1.97 kB / +0.41 kB gzip |
| Seller portal JS chunk | 503.60 kB / 134.10 kB gzip | 510.00 kB / 135.44 kB gzip | +6.40 kB / +1.34 kB gzip |
| Daily Help JS chunk | 30.20 kB / 7.23 kB gzip | 30.20 kB / 7.23 kB gzip | No change |
| Shared index JS chunk | 356.31 kB / 102.09 kB gzip | 356.31 kB / 102.10 kB gzip | 0.00 kB / +0.01 kB gzip |
| Shared CSS | 82.52 kB / 13.80 kB gzip | 82.02 kB / 13.76 kB gzip | −0.50 kB / −0.04 kB gzip |

Affected buyer/order-tracking/seller chunks increased by approximately 1.72 kB gzip in total; the new seller presentation/action code accounts for most of the increase. No dependency was added. The emitted Daily Help chunk is unchanged.

**Not measured:** Lighthouse scores, field Core Web Vitals, LCP/INP/CLS, low-end Android device performance, real 3G/4G network performance, memory/CPU, and visual layout shift in a browser session. The Vite build sizes are not substitutes for field performance measurements.

## 7. Accessibility and manual QA

Source/CI checks verify persistent field labels in the updated seller form, `aria-live`/alert/status feedback in async states, 44px minimum touch-target utility classes on the updated controls, and status text rather than color alone in seller billing/payment states.

**Not run:** axe/WAVE scan, manual keyboard-only traversal, screen-reader walkthrough, computed color-contrast measurement, reduced-motion visual test, or manual screenshots at 360px/390px/430px. The code follows the stated design intent but WCAG 2.2 AA conformance is not claimed. A manual accessibility QA pass is still required.

## 8. Diff size, commits and rollback

- UX-phase compare against baseline contains 1,598 additions and 191 deletions across source, tests, docs and workflow.
- Production source + workflow + mutation runner changed lines: 1,026 (under the 1,500-line target excluding tests/docs).
- Production source alone: 929 changed lines.
- No new runtime dependency.

**Commit-granularity deviation:** the GitHub file-edit interface created separate commits per changed file. The implementation is grouped into five functional slices in the PR, but it does not satisfy the requested “one commit per slice” history. This is recorded rather than misrepresented. A history rewrite into five commits would need to be performed before merge if that exact history requirement is mandatory.

Each functional slice is independently revertable by reverting its corresponding file-change commits; no shared backend/API/schema dependency was introduced by the UX slices.

## 9. Needs human decision / risks

1. PR #458 already contained V57–V59 Flyway migrations from the pre-existing seller billing implementation before this UX phase. This UX work did not edit/add/run migrations. Decide whether those earlier migrations may remain in this same PR despite the new task's no-migration rule; if not, they must be split/reverted by an explicit decision.
2. Seller prepaid top-up UPI/bank instructions and QR are not available from a verified admin-managed source. The UI does not invent payment coordinates.
3. Paid featured listings and AI SaaS billing are not confirmed as implemented revenue mechanics in the repository; neither was added.
4. Analytics remains out of scope pending privacy notice, consent/lawful-basis, retention, and opt-out review.
5. Daily Help online payment/provider payout was not implemented and remains out of scope.
6. CCPA dark-pattern and DPDP review is a design guardrail only; obtain legal counsel review for subscriptions, GST, sponsored placement and personal-data processing.

## 10. Rollback

Revert only the UX file-change commits for the affected slice. No database rollback, payment reversal, order correction, auth change or server deployment is required for the UX changes. Keep PR #458 Draft until the migration decision and manual accessibility review are resolved.
