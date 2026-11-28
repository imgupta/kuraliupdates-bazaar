# Code complexity baseline and engineering policy

## Purpose

This is an informational baseline for the existing React/TypeScript and Spring Boot Java codebase. It identifies high-complexity functions and repeated Java code without blocking feature delivery while the current baseline is being reduced.

## Analyzers

- **TypeScript/TSX:** dependency-free lexical TypeScript analyzer at `scripts/complexity-audit.mjs`. It reports block-bodied function/method cyclomatic and cognitive estimates, source location and approximate size. It excludes test/spec files and skips comments and quoted literals. Expression-bodied arrows are not independently measured.
- **Java:** PMD 7 through the Maven PMD plugin. The ruleset enables PMD's `CyclomaticComplexity` and `NPathComplexity` rules. PMD CPD reports repeated Java token blocks. PMD's current Java ruleset does not provide a Java `CognitiveComplexity` rule; the cognitive score is therefore reported for TypeScript only.
- **Structural inventory:** `scripts/maintainability-audit.mjs` continues to report file/line counts and exact repeated source blocks.

The TypeScript analyzer is an explicitly documented lexical heuristic; it is not an AST parser or SonarQube and its values must not be compared directly with PMD's Java values. PMD findings use PMD's rule implementations and defaults.

## Initial warning thresholds

| Metric | Warning threshold | Initial enforcement |
|---|---:|---|
| TypeScript cyclomatic complexity | > 10 per function | Report only |
| TypeScript cognitive complexity | > 15 per function | Report only |
| Java cyclomatic complexity | PMD default rule threshold | Report only |
| Java NPath complexity | PMD default rule threshold | Report only |
| Java duplication | CPD minimum 100 tokens | Report only |

The first CI runs produce the measured baseline artifact. No existing code is silently declared clean, and no warning is a build failure in this rollout. Threshold enforcement should be introduced only after the initial report has been reviewed and agreed.

## CI outputs

The **Code complexity baseline** job runs the TypeScript AST inventory, PMD complexity analysis and PMD CPD. It uploads JSON/Markdown and PMD XML reports as a single GitHub Actions artifact named `code-complexity-baseline`. Reports are retained for 30 days.

## Refactoring order

1. `OrderService` and order/checkout orchestration: preserve transactional boundaries, pessimistic locks, inventory consistency, rollback and seller suborder semantics.
2. `AdminController`: keep HTTP/auth/validation concerns in controllers; move use-case orchestration into domain-owned services.
3. `AuthService`: isolate OTP, registration normalization and session lifecycle while preserving token hashing, expiry, role scoping and CSRF contracts.
4. `DailyHelpService`: separate slot availability, booking and job lifecycle while preserving atomic slot reservation and OTP transitions.
5. Seller invoice, inventory, commercial terms and returns; then delivery dispatch and tracking.
6. Frontend role portals: extract feature hooks and components only when state ownership and role/permission checks remain explicit.

## Safety rules

- Do not split a transactional method merely to reduce its line count.
- Do not move authorization-sensitive ownership checks into the browser.
- Do not change public API contracts, Flyway history, payment flows, OTP behavior or seller financial calculations as part of complexity-only refactors.
- Add focused unit tests before extracting orchestration; add concurrency/rollback tests for order, inventory and booking paths.
- Review the generated top-function reports, then create small domain-focused refactoring PRs with measurable before/after deltas.

## Local commands

```bash
bun run quality:audit
bun run quality:complexity
cd backend-java-spring
mvn -B pmd:pmd pmd:cpd
```

See the CI artifact for the measured source snapshot. This document intentionally does not hard-code line counts from an older checkout.
