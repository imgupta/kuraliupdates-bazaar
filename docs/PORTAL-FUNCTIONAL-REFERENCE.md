# Portal-wise functional reference

This document maps current web routes to the role experiences and their functional areas. The five portals share the same React application/runtime and Spring Boot backend.

## Portal routes

The shared route resolver is `src/app/routing/routeConfig.ts`.

| Experience | Dashboard | Registration |
|---|---|---|
| Buyer | `/buyer` | `/register/buyer` |
| Seller | `/seller` | `/register/seller` |
| Delivery | `/delivery` | `/register/delivery` |
| Daily Help professional | `/daily-help` | `/register/daily-help` |
| Admin | `/admin` | Admin account provisioning / sign-in |
| Shared | `/`, `/account` | — |

Standalone Vercel portal builds can use a role-specific root entry. That does not create separate backend services or separate domain runtimes.

## Shared identity and session

All roles use OTP request/verification, current-user and role discovery, onboarding status, profile, logout and (where applicable) one-time portal handoff. Active-role binding and account roles are distinct; backend authorization and ownership checks remain mandatory.

Frontend auth client: `src/services/domains/authApi.ts`. Backend auth/session routes are listed in [API](API.md).

## Buyer

- Product discovery, search, categories, seller/product detail and seller comparison.
- Cart, seller-grouped checkout and multi-seller checkout.
- Bargaining/negotiation and accepted-offer checkout validation.
- Seller-direct COD/UPI payment state and payment reference submission.
- Orders, delivery tracking, pickup/delivery status, issue reporting and returns.
- Snapshot-backed order financial breakdown when a financial snapshot exists.
- Daily Help service discovery, professional availability, booking and booking status.
- Optional first-party sponsored card on the order-tracking screen only; configured in the Buyer Vercel project. See [tracking sponsor configuration](TRACKING-SPONSOR-SETUP.md).

Frontend clients include `buyerApi.ts`, `catalogApi.ts`, `buyerOrdersApi.ts`, `buyerPaymentsApi.ts`, `buyerReturnsApi.ts`, `trackingApi.ts` and `negotiationChatApi.ts`.

### Buyer UI navigation and grouped order presentation

The Buyer portal has primary Shop, Daily Help, Orders, Account and Help destinations. Order history and tracking retain per-seller suborder status within a buyer-facing checkout group. Account sub-sections continue to provide profile, saved addresses, current/history orders, Daily Help history and support. No payment, refund, authentication, OTP or backend API semantics are changed by the presentation layer.

See [UI refactor parity matrix](UI-REFACTOR-PARITY-MATRIX.md) for the screen-to-component inventory.

## Seller

Seller dashboard route: `/seller` (role-gated by the shared route/session policy). The shell composes Overview, Orders, Inventory, Add/Edit product, Discounts, Buyer chats, Payments & refunds, Returns, Customer issues, Purchase bills, Billing & prepaid, and Store settings. Workspace tab selection is session-persisted where storage is available. All eleven Seller workspaces (Overview, Orders, Inventory, Payments, Returns, Complaints, Purchase Invoice, Billing, Discounts, Buyer chats and Store settings) are lazy-loaded through a shared accessible loading/error boundary; the product form and Seller header are separate components. This is a bundle-loading and maintainability improvement only. It does not change role guards, seller ownership, API contracts, payment/refund rules or billing calculations.

- Registration, draft continuation, business profile and applicable document upload.
- Admin application/lead CRM review and manual activation.
- Store profile, service area/availability, catalogue, pricing, discounts and stock.
- Purchase invoice upload, OCR/manual review and seller-confirmed inventory posting.
- Order workspace, payment destination, COD/UPI decisions and customer issue/complaint handling.
- Return decision, receipt and seller-recorded refund evidence.
- Commercial terms, financial summaries, seller statements and billing records where configured.

Frontend clients include `sellerApi.ts`, `sellerOnboardingApi.ts`, `sellerPaymentsApi.ts`, `sellerPurchaseInvoiceApi.ts` and `sellerReturnsApi.ts`.

## Delivery

The rider dashboard distinguishes checking dispatch, failed reads, paused pickup availability, inactive profiles and confirmed empty results. A failed pickup request or non-list response cannot confirm an empty queue. A status region names affected reads and warns that retained cards may be stale. Retry dispatch repeats the same read cycle as the ten-second poll, with one cycle at a time. It does not change availability or submit a claim. Stop safely before retrying. Go Online, Go Offline, retry and pickup claim controls have a 48 CSS pixel minimum height.

Local Chromium fixtures at 320, 390 and 1280 pixels check synthetic failures and recovery. They do not verify live rider assignment, route changes, geolocation, OTP or payouts. Existing polling still waits for outstanding requests before another refresh. Real network recovery and physical-device checks remain pending.


- Profile, availability and assigned-role access.
- Available jobs, claim/assignment, pickup and delivery status.
- Handover OTP verification and tracking/location updates.
- Eligible return pickup and handover workflows.

Frontend client: `deliveryApi.ts`.

## Daily Help professional

- Registration appears only when the profile lookup returns HTTP 404 with code `NOT_FOUND` and message `Daily Help professional profile not found`. Other lookup failures offer a retry. The existing provider poll can also restore the dashboard.
- Synthetic Chromium checks at 320, 390 and 1280 px showed registration on HTTP 503 before this change. The recovery view now offers a keyboard-accessible retry at least 44 px high. Live sign-in and booking operations were outside these checks.

- Registration/profile and verification state.
- Availability and slot management.
- Available/assigned jobs and booking status.
- Start OTP, completion OTP or authorized override.
- Earnings and dashboard.

Frontend client: `dailyHelpProviderApi.ts`. Buyer-facing service discovery and booking use `dailyHelpApi.ts`.

## Admin

The founder’s launch direction is to simplify the five existing web portals for mobile use while preserving workflows and commercial rules. Use shared tokens, existing API contracts and small task components. The two-to-three-day launch target remains conditional on release checks.

On `/admin`, Trends remains the default. The review queue opens approvals, disputes or seller documents directly. Orders & delivery includes fleet and Daily Help services. Finance & Seller Management includes billing, UPI verification, delivery pricing, seller records and onboarding. People contains buyers, stores, helpers and the ID directory. Settings contains access, policy, registration, compliance and diagnostics. All tasks returns focus to navigation. Back to overview restores Trends. Counts describe loaded records. An absent badge does not certify an empty queue. Missing overview metrics display a dash.

Seller payment methods loads COD settings and UPI destinations only. **Open disputes** moves focus to the same complaint workspace as the review queue. That workspace owns issue filtering, review, resolution, closure, SLA details and seller suspension policy. Opening it does not submit a payment or complaint decision.

After role and MFA checks, **Finance & Seller Management** loads **Seller billing & prepaid verification** and **Merchant onboarding CRM** independently on first selection. Each section announces loading. A failed import leaves navigation available. **Reload portal** reloads the page, then the admin can reopen the section. No financial request is retried by the loader.

Local production build comparison against #529 `38789ef9` using synthetic Chromium sessions. Sizes sum requested JS assets, including shared modules, with Node gzip per file. They exclude CSS, HTML and API responses.

| Route sequence | JS requests | Raw bytes | Gzip bytes |
|---|---:|---:|---:|
| Baseline Trends, including both workspaces | 1 | 614237 | 154259 |
| Trends | 2 | 509780 | 133843 |
| Then billing | 3 | 588185 | 150860 |
| Then CRM and revisit billing | 4 | 615643 | 157839 |

The initial route saves 104457 raw bytes and 20416 gzip bytes. Opening both sections incurs 3580 additional gzip bytes overall and first-use latency. The entry chunk still triggers the 500 kB warning. These measurements do not establish field Web Vitals. Run `npm run build:admin` and `npx playwright test --config=playwright.local.config.ts admin-orders` to check the build and local navigation, MFA gating and import recovery.

- Seller lead/application CRM, assignment, notes, document review and activation.
- Seller and delivery account operations; Daily Help professional and service configuration.
- Order changes, cancellation, notes, events, refunds and returns.
- Complaint policy configuration and seller suspension controls.
- Search loaded complaints by complaint, order or seller ID. Changing status clears prior actions while the new queue loads. Refresh after an error or unconfirmed update before acting again.
  Local Chromium with synthetic responses at 320, 390 and 1280 px reproduced an actionable Open row after a failed Closed request on 49493744. The corrected view hides that row and increases Refresh from 34 to 44 px. Live MFA and writes remain unverified.
- Seller commercial terms, billing, reconciliation, statements and financial reports.
- Privacy request triage, compliance settings, security audit, MFA and diagnostics.

Admin APIs are feature-specific; exact routes and permission boundaries are in [API](API.md).

## Cross-portal workflow map

| Workflow | Participants | Server-owned control |
|---|---|---|
| Sign-in and role switch | All roles | OTP, session, active role and handoff |
| Seller onboarding | Seller applicant, Admin | Contact verification, document scan and manual activation |
| Catalogue and checkout | Seller, Buyer | Seller ownership, current price, stock and offer validation |
| Multi-seller order | Buyer, Sellers, Delivery | Seller-owned suborders and checkout group |
| Seller-direct payment | Buyer, Seller, Admin | Payment state and evidence; external settlement not inferred |
| Delivery | Seller, Delivery, Buyer | Claim/assignment, pickup, OTP and fulfilment state |
| Returns | Buyer, Seller, Delivery, Admin | Eligibility, return receipt, refund record and external seller payment |
| Daily Help | Buyer, Professional, Admin | Slot reservation, booking, start/completion OTP |
| Seller billing | Seller, Admin | Commercial terms, statements, allocation, credit and ledger |
| Privacy request | Account holder, Admin | User ownership, admin triage and audit |

## Authority and evidence

- Backend session identity, role, ownership and state transitions are authoritative.
- Source implementation does not prove that provider credentials are configured or that a hosted journey has passed.
- Test evidence and hosted runtime evidence belong in release verification, not in this functional map.


## Current implementation traceability refresh (6 December 2026)

| Portal | Main route/entry | Frontend feature/API ownership | Backend source domains |
|---|---|---|---|
| Buyer | `/buyer`, `/register/buyer` | `features/buyer`, `buyer-catalogue`, `buyer-cart-checkout`, `buyer-orders`, buyer account; `buyerApi`, `catalogApi`, `buyerOrdersApi`, `buyerPaymentsApi`, `buyerReturnsApi`, `trackingApi`, `negotiationChatApi` | Auth, BuyerController, BuyerPaymentController, SellerReturnController, DeliveryTrackingController, NegotiationChatController, OrderFinancialReadController |
| Seller | `/seller`, `/register/seller` | `features/seller`, seller workspaces; `sellerApi`, `sellerOnboardingApi`, `sellerPaymentsApi`, `sellerPurchaseInvoiceApi`, `sellerReturnsApi` | SellerController, SellerRegistrationDraftController, SellerOnboardingLeadController, SellerApplicationController, SellerDocumentController, SellerBusinessController, SellerPaymentController, SellerBillingController, SellerReturnController |
| Delivery | `/delivery`, `/register/delivery` | `features/delivery`; `deliveryApi`, `deliveryReturnsApi`, `trackingApi` | DeliveryController, SellerReturnController, DeliveryTrackingController |
| Daily Help professional | `/daily-help`, `/register/daily-help` | `features/daily-help`; `dailyHelpProviderApi` | DailyHelpController and admin configuration/verification operations |
| Admin | `/admin` | `features/admin` tabs/workspaces; `adminApi` | AdminController and dedicated order, onboarding, document, payment, finance, billing, privacy, MFA and diagnostics controllers |

### Important state and ownership rules

- The same authenticated account may have multiple roles. Role selection/active-role state is distinct from the underlying role-profile linkage.
- Buyer multi-seller checkout groups seller suborders for buyer display and delivery dispatch; seller order/payment/financial state remains independently owned.
- Delivery route membership and ordered stops are persisted projections. Each commercial order retains its own state and identity.
- Return cases use a separate return lifecycle and do not join forward delivery route capacity.
- Daily Help slot availability is not a reservation hold; booking creation revalidates conflicts on the server.
- Seller document and invoice uploads are private and scoped. OCR candidates are untrusted until seller review.
- Seller payment references, refund references and top-up proof records are evidence; they are not proof of external settlement.
- Admin draft financial configuration, approval and activation are separate states.

See [API](API.md) for the source route inventory and [All flows end-to-end](ALL-FLOWS-END-TO-END.md) for request-to-persistence sequences.


## Validation ownership

UI input constraints and custom form validators are documented separately from backend authority. Buyer/seller registration, checkout, seller catalogue, Daily Help, delivery, returns, uploads and admin finance all have backend checks beyond the visible controls. See [Validation Reference](VALIDATION-REFERENCE.md) for the field rules, DTO annotations, service checks, test references and UI/backend mismatches.

## Shared portal UI primitives and feedback

**Source scope:** this revision, based on main `3772bde4d089575c2e52345237876d448e242c8b` (30 December 2026). Implementation/reference, not hosted runtime evidence.

All five role entries (`src/entries/{buyer,seller,delivery,daily-help,admin}.tsx`) and the combined Bazaar use `src/app/PortalAppShell.tsx` and globally import `src/index.css`. The existing routes and access conditions are unchanged. The shared UI kit does not call APIs or alter identities, sessions, order/payment calculations, data writes or portal-specific workflows.

| Component/state | Source and interaction | Responsive/accessibility contract |
|---|---|---|
| Shared design roles | `src/shared/design-tokens.css`: surfaces, text, status, control, focus, radius, spacing and motion roles; shared primitive defaults use CSS components-layer classes. | Caller utility classes may override defaults; released Seller semantic aliases in `src/index.css` are retained. Control baseline is 44 × 44 CSS pixels for icon controls, 44px minimum height for buttons and fields. |
| Buttons, cards and feedback | `src/shared/ui/index.tsx`: Button variants remain primary, secondary, quiet and danger; IconButton has supplied accessible label; Badge status uses visible caller content; ErrorState retains “Something went wrong” and “Try again” defaults; the retry action does not submit its containing form. | Prominent focus indication and semantic status contrast; existing Button form submission behavior and native disabled controls are retained. |
| Sheet and Modal | A shared DialogSurface renders the supplied title and an icon button labeled “Close”. Backdrop click and Escape dismiss via the supplied callback. | Sheet is bottom-aligned on mobile and centered at the small breakpoint; Modal is centered. Content scrolls within dynamic viewport height and respects the bottom safe area. Keyboard focus begins at the first visible enabled control, cycles within the topmost modal, ignores hidden/inert/disabled controls and returns to the connected opener when it closes. The shared hook also serves the existing Buyer dialogs. |
| Tabs and Field | Tabs selects the supplied ID, supports Left/Right/Home/End, and skips disabled tabs; optionally link IDs supplied as tabId/panelId. Field renders supplied label/hint/error; a direct input or select with the matching id receives the generated description reference plus any existing references, and aria-invalid on error. | One tab stop for enabled selected tab; visible/error text and keyboard controls work without mouse. Existing component props remain supported. |
| Shared portal notification and loading | `PortalAppShell.tsx` uses the existing shared Toast, now isolated in `src/shared/ui/Toast.tsx` and re-exported from the UI kit, with the original message and success/info/error tones; `usePortalUiState.ts` retains the 4-second duration and cancels a previous timer when its toast is replaced. Loading copy is unchanged: “Loading secure portal…”, “Securely opening your profile…” and “Opening your authorized portal…”. | Success/info use a polite status; errors use an assertive alert. Long text wraps, notifications respect bottom safe area and leave room for the Buyer navigation/dock. Loading states are announced as status. |
| Reduced motion | `src/shared/design-tokens.css` respects the system preference across the `#root` mounted application and existing `.ku-motion-safe` opt-in surfaces. | Animations, transitions and smooth scrolling are minimized for reduced-motion users; normal-motion UI remains unchanged by this preference rule. |

Verification: `e2e/local/shared-ui.spec.ts` uses an isolated Vite fixture and synthetic UI state only. It covers nested dialog focus and opener restoration, disabled/ineligible controls and radio-group traversal, tab navigation and panel linkage, Field descriptions and invalid state, native form submission, 320/390/768/1280px responsive layout, control size and visible focus, caller style override, reduced-motion behavior, live toast semantics and the replacement timer. The existing local CI Playwright suite automatically discovers the spec. Run `bunx playwright test --config=playwright.local.config.ts e2e/local/shared-ui.spec.ts` with Playwright Chromium installed; run `bun run lint` and `bun run build` for source/build validation. The isolated local validation used the exact main archive plus this change: TypeScript and all six Vite builds passed; 5 new Chromium cases, 11 existing mocked-browser cases, 25 seller regressions and 5 shared formatter regressions passed. One existing port-4173-specific mocked handoff case was excluded only from the isolated local run to avoid colliding with another task; normal CI still runs it. The two unregistered historical source-pattern suites, buyerUiFoundation and cartDrawerResponsiveLayout, have five pre-existing failures on pristine main (stale import and utility-class patterns); the same five cases remain outside this change. Combined build gzip measurements from the same local dependency set: entry 98.80 to 99.00 kB, lazy UI chunk 1.74 to 1.99 kB, CSS 14.56 to 15.41 kB. The admin >500 kB minified chunk warning also exists before this change. CI and hosted verification must be recorded against the resulting exact commit; no real customer data, transaction, migration, WCAG certification or Core Web Vitals measurement is implied by these tests.

### Rider dispatch validation

When going online succeeds but the subsequent pickup read fails, the dashboard keeps the confirmed online state and offers Retry dispatch. Retry does not resubmit availability. The synthetic 503 fixture previously displayed live dispatch and an empty list at 320, 390 and 1280 CSS pixels. It now reports unconfirmed pickup availability. The availability control increased from 32 to 48 CSS pixels high. The separate intercepted availability test checks that only one update occurs. No real rider requests or transactions are required.

### Rider handover confirmation · Local validation on #529

Main 3772bde4 and UI base 163c059b already trim and validate four digits, covering the identical corrections in #27 and #28. #25's duplicate-submit concern remained, while its historical API call and escaped expression no longer fit the active implementation. The portal uses useMarketplaceOperations → useOrderDeliveryOperations → deliveryApi.verifyDeliveryOtp. Two clicks and Enter during a delayed response produced three intercepted POSTs before this change.

A per-job lock protects verification and resend. Pending controls are disabled. Only an explicit successful server response confirms delivery. A confirmed stale card stays locked for the mounted dashboard. Rejection retains input. An uncertain result prompts a status check and refreshes dispatch without another verification. No local payment, payout or delivery update is inferred. DeliveryService still owns rider and order locks, assignment, status, OTP and accounting checks.

Local Chromium with synthetic dispatch, intercepted requests and the actual dashboard and completion hook: one pending verification at 320, 390 and 1280 px. All 10 rider browser checks, 27 delivery/module checks, TypeScript and delivery build passed. Direct JDK/JUnit ran 44 DeliveryService tests using cached dependencies. No live authentication, OTP, Oracle concurrency or payout was tested. Recheck after deployment before retiring historical PRs. A remount resets the UI lock and separate tabs still rely on backend serialization.

### Rider payout display · Local follow-up

AvailableDeliveryJobResponse, DeliveryJobResponse and the route summary expose no authoritative job payout estimate. A missing distance previously produced ₹51 on both job lists and the claim button. The dashboard now says the estimate is unavailable and retains the server route distance. Only finite numeric todayEarnings and totalEarnings from the rider profile are displayed as money. Missing earnings remain unavailable and explicit zero is preserved. The backend determines any route credit at completion.

The assigned-jobs feed controls handover cards. Cached orders cannot repopulate removed jobs. A confirmed claim refreshes assignments, and stale assignment/profile reads disable collection and verification. Synthetic Chromium checked missing, zero and ₹123.45 earnings, cancelled and stale jobs, a two-store claim with collection still required, resend exclusion, rejection, lost response and stale confirmed cards. All 13 rider cases, 27 frontend checks, source TypeScript and delivery build passed. Live route settlement, Oracle, authentication and competing device updates remain unverified.

### Rider dispatch freshness

Malformed assignment and route responses preserve the last known cards and show a retry warning. Only a valid empty assignment array clears all assignments. An unknown route blocks claims. With a verified inactive route, a verified available pickup remains claimable during an assigned-feed outage if no active orders are known. Handover and location sharing require fresh assignments and a confirmed rider profile. A claim or collection followed by an unreadable refresh requires a new dispatch read before continuing. Earlier polls cannot overwrite that outcome.

Local Chromium coverage in `e2e/local/rider-stale.spec.ts` uses intercepted reads and a synthetic claim callback. It covers malformed and unavailable responses, retry, confirmed empty state and post-claim recovery. Live session changes, device GPS and server-side claim concurrency require separate verification.

## Launch priority — buyer navigation and delivery tracking

Keep the five existing portals. A buyer with only shopping access sees shopping, orders and support without a profile switch. A registered profile is not proof of approval. The header checks the requested profile against authenticated onboarding status, including ACTIVE riders, and shows the compact switcher only for multiple eligible roles. Applications remain reachable from the account menu and existing registration routes. Root access still requires the server role, admin flag and root identity. Visibility never grants access. Keep server handoff, authorization and MFA checks in place.

Buyer tracking reuses the selected order snapshot. Rider tracking refreshes after the previous request completes. MapLibre GL JS 5.24.2 loads on demand with a same-origin worker and [OpenFreeMap Liberty](https://openfreemap.org/quick_start/). Seller, rider and customer markers are local. New samples update the same map, preserving pan and zoom when the marker set is unchanged. Tile requests disclose IP and the approximate viewed area to the public provider. Do not include order IDs, addresses or GPS parameters in those requests. Preserve source attribution and check [public service terms](https://openfreemap.org/tos/) before launch. There is no uptime guarantee.

Keep text tracking available without WebGL or after map errors. If already configured, Google Maps is an explicit fallback. A straight-line distance is only a visual aid. GPS uploads still go to KuraliUpdates. Routing, fees and payouts are independent of the renderer. An offsetless server timestamp supports elapsed time since observation only. Require an offset-aware API time before treating that elapsed time as the absolute age of a location.

Local release checks use synthetic roles, locations and intercepted styles. Validate authenticated cross-portal handoff, real device memory and network cost, tile availability and attribution, and GPS freshness before public rollout. The on-demand vector JS, CSS and worker together add about 1.48 MB uncompressed before map data. Buyer and delivery entry JS changed from 133.92 to 134.22 kB and 108.11 to 108.32 kB gzip respectively in local builds.
