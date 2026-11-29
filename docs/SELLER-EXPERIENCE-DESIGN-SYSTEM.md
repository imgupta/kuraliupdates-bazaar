# Seller Experience Design System

**Status:** Shared action/navigation foundations and the scoped semantic token foundation are implemented in PR #450; full seller-wide token adoption and manual accessibility validation remain open.  
**Companion:** [Single-PR Seller Implementation Plan](SELLER-EXPERIENCE-IMPLEMENTATION-PLAN.md).  
**Scope:** Seller web now; shared contract for future iOS/Android, with native implementation deferred.

## Implementation mapping — 29 November 2026

Implemented in the current PR branch:
- `SellerActionButton`: accessible pending state, immediate visible progress, focus-visible and reduced-motion behavior.
- `SellerWorkspaceNavigation`: mobile selector and desktop workspace navigation.
- `SellerOverviewWorkspace`, `SellerOrdersWorkspace` and `SellerInventoryWorkspace`: extracted focused responsive workspaces for task queues, searchable order lifecycle queues and stock-filtered catalogue management.
- Selected seller order, return, complaint, payment and purchase-bill actions now use the shared pending-feedback primitive or scoped busy state.
- Safe workspace selection is retained in tab-scoped session storage; the unsaved Add/Edit Product form is excluded from persistence.
- `src/index.css` now defines a seller-scoped semantic palette mapped to the existing Tailwind slate/blue/status values; `SellerActionButton` and workspace navigation use the shared focus-ring token. The scope is limited to `.seller-experience` and does not alter other portals.
- Seller document, address, availability, catalogue and discount mutations now attempt authoritative read-back after uncertain failures and explicitly warn against blind retries.

Still planned/unverified: extend semantic tokens across every seller surface after the full colour/contrast audit, exhaustive success/failure/unknown-outcome coverage for every seller action, screen-reader/manual accessibility review, real-device/200% zoom validation and native platform adaptations. The component contracts below remain the target standard; do not assume every listed component exists.

## 1. Principles

1. Task-first: surface the next seller action before vanity metrics.
2. Seller language: plain words, explicit status and next step; avoid internal domain jargon.
3. Preserve trust: show server-owned state, seller-direct money flow and clear responsibility boundaries.
4. Immediate feedback: every mutation acknowledges immediately and resolves to success, failure or unknown outcome.
5. Mobile-first, low-bandwidth: critical content first, progressive loading, resilient forms and no table-only workflows.
6. Consistent but native: share semantics/tokens/workflow rules across platforms, not identical navigation or controls.
7. Accessible by default: semantic structure, keyboard/focus, contrast, non-colour status, screen-reader announcements and reduced motion.

## 2. Source baseline and current implementation notes

At baseline \`31b036e7744ec63809cd9508786600d86d3c8b8d\`, \`/seller\` mounts the Seller dashboard through \`src/features/seller/SellerPortal.tsx\`; \`SellerDashboard.tsx\` is a compatibility export. The portal owns workspace state and coordinates seller/product/order/discount/document/onboarding/payment data, with 15-second order/payment polling. PR #450 extracts Home, Orders and Inventory into focused workspaces; dedicated workspaces also exist for seller payments, returns, complaints and purchase invoices. Exact visible labels, route aliases, responsive behavior and all API calls must be re-audited at implementation PR base.

The design tokens below are semantic names and intent only. Do not invent final colour/spacing values before inspecting the current Tailwind/theme palette and agreeing brand direction.

## 3. Semantic token contract

| Token family | Required semantic names | Use |
|---|---|---|
| Colour | \`surface.canvas\`, \`surface.panel\`, \`surface.raised\`, \`text.primary\`, \`text.secondary\`, \`text.muted\`, \`border.default\`, \`action.primary\`, \`action.secondary\`, \`focus.ring\` | Layout, text, controls, focus |
| Status | \`status.info\`, \`status.success\`, \`status.warning\`, \`status.danger\`, \`status.neutral\` plus subtle backgrounds | State meaning; never rely on colour alone |
| Typography | \`type.display\`, \`type.heading\`, \`type.title\`, \`type.body\`, \`type.label\`, \`type.caption\`, \`type.numeric\` | Hierarchy, legibility, aligned money/count values |
| Spacing | \`space.1\` through \`space.8\` | Consistent 4px-derived scale after existing-style audit |
| Shape | \`radius.control\`, \`radius.card\`, \`radius.dialog\`, \`radius.pill\` | Controls, surfaces and status chips |
| Elevation | \`elevation.card\`, \`elevation.popover\`, \`elevation.dialog\` | Layering only where needed |
| Motion | \`motion.fast\`, \`motion.standard\`, \`motion.slow\`, \`motion.reduce\` | Acknowledgement and transitions; respect reduced motion |
| Layout | \`layout.content.max\`, \`layout.nav.width\`, \`layout.mobile.gutter\`, \`layout.sticky.offset\` | Consistent shell and safe sticky controls |

Token implementation may be CSS custom properties, Tailwind theme extension or the repository's existing token mechanism. Do not add a parallel styling system or choose arbitrary values before auditing current styles. Semantic token values should be exported in a machine-readable form only when the frontend/native consumers are ready to use them.

## 4. Component contracts

### Buttons
- Primary: one primary action per content region; explicit verb and object (“Accept order”, “Save stock”).
- Secondary: alternate safe actions; destructive actions visually distinct and explicitly labelled.
- Icon-only controls require accessible names and adequate hit area.
- Disabled state must communicate why action is unavailable where practical.
- Pending state changes label and announces status; prevent duplicate activation.

### SellerActionButton
Inputs: action label, pending label, optional success label/icon, disabled reason, operation key and resource key. States: idle, acknowledged, pending, succeeded, failed, outcome-unknown. The component renders feedback but does not decide server business rules or retry safety.

### InlineActionFeedback
Displays contextual pending/success/failure/unknown text and a safe next action. Keep feedback adjacent to the control/record; never rely solely on toast disappearance.

### OperationNotice
For work that can outlive a component or navigation. Shows safe operation description, current state, affected record link and reconciliation/retry action only when safe. Do not persist secrets or request payloads.

### Forms
- Labels remain visible; placeholders are examples, not labels.
- Validate on submit and at field exit where appropriate; server validation remains authoritative.
- Map field errors to fields and provide a summary for long forms.
- Preserve user input on server/network failure.
- Warn before discarding meaningful unsaved changes.
- Use correct input modes for numeric, phone, amount and search fields; avoid custom keyboards where native controls suffice.

### Lists and records
- Each row/card exposes identity, current status, key context and one clear primary action.
- Filters/search have visible active state, clear/reset and empty results.
- Mobile converts dense tables to labelled stacked records; do not hide essential columns.
- Long lists paginate or incrementally load; preserve filter context.

### Status and deadlines
- Status text is always visible; colour/icon is supplementary.
- Display server-provided timestamps in the user's locale and state the timezone where ambiguity matters.
- Do not derive SLA deadlines, payment settlement or return eligibility in presentation code.

### Confirmations and dialogs
Use confirmation only for irreversible, destructive or materially consequential actions. State the affected order/return/product and consequence. Keep dialogs keyboard accessible and prevent background interaction; on mobile use a full-screen sheet when needed.

## 5. Async action state machine

\`idle → acknowledged → pending → succeeded | failed | outcome-unknown\`

| State | UI behavior | Retry rule |
|---|---|---|
| Idle | Normal control | Allowed if current server state permits |
| Acknowledged | Immediate pressed/selected visual state and contextual pending label | Not yet |
| Pending | In-context progress; disable conflicting duplicate action only | No duplicate request |
| Succeeded | Reconcile authoritative response; show contextual confirmation | Only a new deliberate action |
| Failed | Explain cause; preserve input; show safe correction/retry | Only after cause resolved and retry safe |
| Outcome unknown | Explain request may have reached server; reconcile current record | Never blind-retry high-impact mutation |

Use indeterminate progress when duration is unknown. Use determinate progress only when total work and completed work are trustworthy. Do not fake percentages. Screen-reader users receive meaningful text through appropriate live regions; a spinner alone is not a status. Respect \`prefers-reduced-motion\`.

Local pending guards improve usability but do not guarantee idempotency. Order/return/payment/complaint mutations require backend-owned state validation and, where retry semantics demand it, a separately approved idempotency contract. If timeout happens after dispatch, fetch current state before re-enabling a sensitive action.

## 6. Responsive behavior

| Viewport | Layout behavior |
|---|---|
| 320–359 CSS px | Single column; compact but labelled navigation; stacked records; no horizontal page scroll |
| 360–767 CSS px | Mobile workspace switcher; stacked cards/forms; sticky primary action only when it does not cover content |
| 768–1023 CSS px | Compact navigation/rail; two-column overview only when content remains readable |
| 1024+ CSS px | Persistent navigation and constrained content width; tables where they improve scanning |

All widths: long names/addresses wrap, currency and IDs remain readable, touch controls have a 44×44 CSS px design target, keyboard focus is visible, virtual keyboard does not hide submit/error, zoom to 200% remains usable. Test actual Android Chrome as well as emulation.

## 7. Low-bandwidth and resilience

- Render essential task/status text before secondary images, charts or decorative content.
- Lazy-load nonessential imagery; use correctly sized images and stable placeholders.
- Paginate or incrementally load long lists; avoid refetching all workspaces after a local mutation.
- Keep form drafts during network failure; never imply offline mutation succeeded.
- Provide retry that is safe for the operation; reconcile unknown outcome first.
- Avoid polling while tab hidden where safe, and clean up timers/subscriptions; do not let polling overwrite a pending edit.
- Show partial page data when one independent endpoint fails.

## 8. Accessibility and localisation

- Semantic headings, landmarks, buttons, labels and form associations.
- Full keyboard support, logical focus order, visible focus, focus restoration after dialogs and no keyboard traps.
- Announce asynchronous state changes and validation errors; do not move focus unexpectedly for routine success.
- Contrast must meet WCAG 2.2 AA; state never depends on colour alone.
- Respect reduced motion and browser text zoom.
- Layouts and strings tolerate English, Hindi and Punjabi text expansion; use resource-backed strings and locale-aware number/currency/date formatting.
- Avoid icon-only meaning, idioms and unexplained abbreviations. Policy/legal translations require review.

## 9. Cross-platform contract

**Shared:** semantic tokens, terminology, status vocabulary, business workflow, validation rules, action-feedback state machine, API DTO semantics, permissions and accessibility intent.

**Web-specific:** responsive shell, browser history/deep links, keyboard focus, browser file upload and web live regions.

**iOS/Android-specific (future only):** native navigation, safe areas, system controls, haptics, push notification presentation, camera/document picker, platform accessibility APIs and lifecycle/background operation handling.

Do not force identical component geometry across platforms. Share meaning and interaction guarantees, then implement idiomatically.

## 10. Governance

This specification is partially implemented. The implementation PR must map every implemented token/component to actual source files, update source-backed route/API documentation, test all states and complete the [India PR Governance](INDIA-PR-GOVERNANCE.md) template. No legal, residency, payment or security approval is implied by a design-system document.

## 29 November 2026 — implementation status correction

The PR follow-up now also reconciles uncertain complaint-response, UPI destination-save and purchase-bill posting outcomes. The complaint response draft is retained when the request fails; payment settings and invoice state are reloaded before the seller is told how to proceed.

The semantic token contract remains **planned, not implemented**. No final token values or global class migration should be introduced until the current Tailwind v4/theme usage, existing brand palette, contrast and all seller surfaces are inventoried. Manual keyboard/screen-reader/contrast and real-device checks remain unverified. The web implementation does not include native iOS/Android adaptations.


## 29 November 2026 — scoped semantic token foundation

The current seller shell now scopes semantic CSS variables in `src/index.css` using the palette already present in the seller UI. Shared action buttons and workspace navigation consume the focus-ring token. This is a foundation, not a complete migration: the remaining seller screens still contain explicit Tailwind colour/spacing classes and require a source-backed inventory plus contrast verification before broad replacement.


## 12. Seller token and accessibility implementation checkpoint — 29 November 2026

The follow-up after PR #450 adds a compatibility bridge in `src/index.css`: the released neutral Tailwind utility classes used within `.seller-experience` resolve through the seller semantic surface, text, border and focus variables. This preserves the current palette values while creating one scoped source of truth for neutral styling. Interactive controls inside the seller experience receive a consistent visible focus outline, and reduced-motion preferences suppress transitions/animations.

This is an incremental migration, not a claim that every seller component now uses semantic token names directly. Status colours (success, warning, danger and informational states), component-specific dimensions, spacing, radius and elevation still need a complete token-by-token contrast and usage audit before replacing their utility classes.

Follow-up accessibility corrections associate visible labels with return rejection reason, return inspection notes, refund reference, complaint response and purchase-bill upload controls. The purchase-bill upload help text is programmatically associated. The shop-address editor now exposes a labelled modal-dialog role.

Automated assertions in `tests/sellerExperience.test.mjs` verify these source contracts. They do not prove browser accessibility, modal focus containment/restoration, screen-reader usability, WCAG contrast, responsive rendering or physical-device behavior. Those remain manual release checks.

**Remaining verification:** keyboard-only and screen-reader testing; modal focus management; WCAG 2.2 AA contrast audit for all states; 320/360/390/768/1024+ px and 200% zoom; Android/iOS browser checks; slow-network/large-catalogue testing. Do not mark the design system complete until these are evidenced.
