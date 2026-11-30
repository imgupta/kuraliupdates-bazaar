# Revenue-flow UX research

**Repository:** `imgupta/kuraliupdates-bazaar`  
**Branch inspected:** `feature/seller-revenue-billing`  
**Pull request:** [#458 — Seller revenue billing, per-order charges and prepaid balance](https://github.com/imgupta/kuraliupdates-bazaar/pull/458)  
**Research date:** 30 November 2026  
**Target context:** Kurali, Punjab; first-time buyers and local shopkeepers; mobile-first web on low-end Android and 3G/4G.  
**Method:** GitHub source inspection on the PR head, existing project source-inventory/design documents, and primary external sources. No production analytics, production data, staging mutations, or local build measurements were used.

## 1. Executive summary

The existing revenue model is broader than a single checkout. The source confirms these live product journeys:

1. Seller onboarding and product listing/inventory maintenance.
2. Buyer discovery, product detail, seller comparison and bargaining.
3. Cart, discounts/coupons, fulfilment selection, delivery fee and order review.
4. COD or seller-direct UPI payment, with per-seller payment references and seller confirmation.
5. Seller order fulfilment, buyer tracking/support and seller-funded refunds.
6. Daily Help discovery and booking; the booking price is snapshotted, but the documented flow does **not** include online payment or escrow.
7. Seller commercial terms, commission ledger, subscription invoices, and the new PR #458 billing/prepaid workspace.

The highest-confidence UX risk is not a lack of features; it is the cognitive cost of understanding the full payable and the seller-direct payment responsibility. Checkout already renders an itemized total, but the cart and checkout repeat slightly different totals, the free-delivery progress banner is a prominent threshold nudge, and the checkout screen has a two-step review/payment sequence with a long vertically stacked form. Seller billing on the PR head is functionally broad but compressed into dense JSX, uses weakly typed `any` records, and places seven account metrics and multiple ledgers/invoices in one scrolling workspace.

No analytics implementation or funnel dataset was established by the source set inspected. Therefore drop-off risks below are hypotheses, not measured abandonment claims.

## 2. Revenue-model scope inventory

| Revenue / conversion mechanic | Repository evidence | Include in this UX PR? |
|---|---|---|
| Third-party seller product sales and commission | `ARCHITECTURE.md:38-40`; `SellerPortal.tsx`; `SellerCommercialLedgerService` described in seller billing plan | Yes, presentation only |
| Own-store grocery sales | Own inventory and buyer catalogue/checkout path; no separate payment path identified in the inspected buyer source | Yes where shared buyer experience applies; no own-stock accounting changes |
| Buyer product discounts and store bill discounts | `CartDrawer.tsx:67-72,251-262,343-362`; `ProductCard.tsx:18-35,73-80` | Yes, show clearly; do not recalculate |
| Coupon redemption | `CartDrawer.tsx:38-64,264-329` | Yes, optional and user-initiated only |
| Bargaining / negotiated price | `CartDrawer.tsx:194-208`; `NegotiationChatModal.tsx`; buyer lifecycle documentation | Yes, explain pending/accepted/rejected states; no negotiation logic changes |
| Delivery fee and free-delivery threshold | `CartDrawer.tsx:107-129,364-373`; `CheckoutModal.tsx:96-99,160-167,313-321` | Yes, transparency only; no fee calculation changes |
| Store pickup | `CheckoutModal.tsx:95-99,169-187,313-321` | Yes, make selection and fee consequence clearer |
| COD and seller-direct UPI | `CheckoutModal.tsx:64-92,222-260`; `BuyerSellerPaymentPanel.tsx:54-95`; `BUYER-PORTAL-PAYMENT-LIFECYCLE.md` | Yes, presentation only; preserve all payment states and APIs |
| Seller UPI destination verification and payment confirmation | `BUYER-PORTAL-PAYMENT-LIFECYCLE.md` API and state inventory; seller payment workspace | Yes, clarify payee, amount and confirmation status; no auth/payment mutation |
| Seller refunds / issue handling | `BuyerSellerPaymentPanel.tsx:44-50,88-94`; buyer lifecycle docs | Research only; preserve refund flow |
| Daily Help booking | `DailyHelpHome.tsx` (buyer discovery/booking UI); `dailyHelpApi.ts:5-45`; `DAILY-HELP-END-TO-END.md:78-80,198-242` | Yes, UI clarity only |
| Seller subscription and commission billing | `SellerPurchaseInvoiceWorkspace.tsx`; seller billing APIs; PR #458 `SellerBillingWorkspace.tsx` | Yes, seller-facing explanation and hierarchy only |
| Prepaid seller top-ups and monthly statements | PR #458 `SellerBillingWorkspace.tsx:8-37`; billing controller and services in PR | Yes, presentation only; no new accounting behavior |
| Featured local finds | `OnlineShopHome.tsx` and buyer experience inventory | Research only: no paid placement entitlement/pricing source confirmed |
| AI/OCR/SaaS usage charges | No customer-facing paid AI product or billable usage path confirmed in inspected repository | Out of current implementation scope; do not invent revenue features |

**Important distinction:** the product has both buyer-facing delivery charges and seller-side commission/platform-fee billing. They are different payers and must never be merged into one “platform fee” label. Buyer payments remain seller-direct; Daily Help online payment was explicitly not found in the documented implemented flow.

## 3. Source audit by journey

### 3.1 Seller onboarding, listing and inventory

| Evidence | What the source does today | UX observations / evidence gaps |
|---|---|---|
| `src/features/seller/SellerPortal.tsx:39-88` | Seller state, products, orders, discounts, documents, billing and workspace state are orchestrated in one portal. Product form defaults are held in the portal. | Broad orchestrator owns many domains. Listing fields are not yet a guided progressive flow. |
| `SellerPortal.tsx:90-135` | Nine seller data sources load with `Promise.allSettled`; partial failure becomes a warning and the page can continue. | No per-section retry detail in this source excerpt; verify in UI. |
| `src/components/Seller/SellerInventoryWorkspace.tsx:28-55` | Inventory title, Add product, low/out-of-stock cards, search and stock filter. | Good task-first inventory entry. Some controls have small text; stock cards need touch-target audit. |
| `SellerPortal.tsx:87-88` | Add/edit product form model includes title, category, MRP, seller price, discount, stock, unit, image and description. | Tenure of the form and validation/error UX require targeted visual QA; the form is in the large portal rather than a dedicated presentation component. |
| `docs/SELLER-PORTAL-SOURCE-INVENTORY.md:10-31` | Documents product CRUD, documents/onboarding, discounts, payments, returns, complaints, purchase invoices and bargaining. | Existing source inventory is useful but predates the billing workspace and needs a revenue UX overlay. |

**Tap/field baseline:** product creation exposes at least eight business fields (title, category, MRP, seller price, discount, stock, unit, image, plus optional description); exact tap count is not statically meaningful because it depends on seller data and validation. The UI should group product identity, selling price and stock, then show a plain-language review. No code-backed field-level funnel exists.

**States:** portal has initial loading and partial-load warning; inventory has empty/filter states; mutation-level field validation and retry must be confirmed on screen. Do not invent OCR/listing automation in this UX task.

### 3.2 Buyer discovery, product detail, comparison and bargaining

| Evidence | What the source does today | UX observations / evidence gaps |
|---|---|---|
| `src/components/Buyer/OnlineShopHome.tsx:14-20,64-81` | Buyer catalogue owns filters, selected product, saved lists, recent items and product-detail/compare modals. | Discovery has many merchandising surfaces; distinguish organic and any future sponsored placement clearly. |
| `src/components/Buyer/ProductCard.tsx:18-35,39-60,73-116` | Calculates displayed effective price from seller price and discount; shows MRP, savings, seller details, compare, bargain, ADD and quantity controls. | Product card has many competing actions. Text/icon controls and small secondary labels need a 44px touch audit. |
| `docs/BUYER-PORTAL-EXPERIENCE.md:14-21` | Search suggestions, category/filter shelves, product details, seller comparison, cart, checkout and order tracking are mapped. | This is the best existing buyer flow inventory; analytics are absent from the evidence. |
| `CartDrawer.tsx:194-208` | Bargain pending, accepted, rejected, expired and closed states are surfaced. | The pending offer copy correctly says checkout can proceed at catalogue price. Keep this distinction prominent; do not imply pending offers are discounts. |

**Tap/field baseline:** discovery can proceed with search/category/filter; a product card can open details, compare, bargain, add, or change quantity. Exact tap counts vary by route and saved state. No event data confirms which action is used most.

### 3.3 Cart, coupons, delivery and checkout

| Evidence | What the source does today | UX observations / evidence |
|---|---|---|
| `src/components/Buyer/CartDrawer.tsx:107-129` | Displays a free-delivery threshold progress bar, amount remaining, threshold and standard delivery fee. | Threshold is prominent and encourages increasing basket size. It must remain truthful, non-coercive, and secondary to the actual payable. No false scarcity or preselected add-ons. |
| `CartDrawer.tsx:164-249` | Item cards show unit price, bargain state, quantity controls and remove action. | Compact controls; touch target and accessible names require review. |
| `CartDrawer.tsx:264-329` | Coupon code field, Apply action, removable applied coupon and available coupon chips. | Coupon is optional; chips are user-clicked. Keep no coupon preselected. |
| `CartDrawer.tsx:335-399` | Item subtotal, product savings (explicitly marked already reflected), bill discount, coupon, delivery fee, savings and final payable. | Repeated “savings” rows risk confusion if not clearly labelled as informational vs deductions. The current note that savings are already included prevents double-counting. |
| `src/components/Buyer/CheckoutModal.tsx:31-99` | Checkout derives item subtotal, delivery fee, total, pickup total, payment options and loading/error states. | Uses a two-step `review` / `payment` flow; some values derive from existing cart calculations, which must remain untouched. |
| `CheckoutModal.tsx:101-134` | Submits existing createOrder action after requiring address for delivery; no extra price calculation here. | Submission error path depends on upstream context; the modal does not show a local catch/error message in this handler. Do not alter order action behavior. |
| `CheckoutModal.tsx:160-187` | Delivery charge/ETA banner and multi-seller delivery/pickup options. | Delivery charge and ETA share one small banner. Show fee, fulfilment mode and timing as separate, readable facts. |
| `CheckoutModal.tsx:189-220` | Saved address selection and missing-address warning. | Missing-address state is clear but only says add an address in My Addresses. |
| `CheckoutModal.tsx:222-260` | Seller-specific COD/UPI options, loading/error and UPI payee-confirmation explanation. | Payment method depends on all sellers in multi-seller basket. Make this constraint understandable without changing availability rules. |
| `CheckoutModal.tsx:263-340` | Exact item review, quantity controls, item total, savings, discounts, delivery fee, final total and step-specific CTA. | Complete pre-commitment bill is present. The screen can be simplified by hierarchy, not by removing line items. |

**Fields and taps:** checkout requests buyer name/phone, fulfilment/address, then payment method; exact field count depends on saved-address availability and selected fulfilment. Payment-options API is fetched per seller. No analytics identifies where users abandon.

### 3.4 Seller-direct UPI payment and post-order

| Evidence | What the source does today | UX observations |
|---|---|---|
| `src/components/Buyer/BuyerSellerPaymentPanel.tsx:13-31` | Loads one or multiple seller payment records; error can be shown; 404 may return no visible section. | No explicit loading state; if request is pending, component can briefly render nothing. |
| `BuyerSellerPaymentPanel.tsx:54-75` | Displays payee, seller payable, verified UPI ID, copy action, UPI intent and explicit no-auto-confirm warning. | Strong trust boundary. Improve status hierarchy and action feedback only; do not treat app return/UTR as payment success. |
| `BuyerSellerPaymentPanel.tsx:77-95` | UTR submission, waiting seller confirmation, confirmed/expired states and seller-funded refund request. | Text fields and small buttons need touch-target and field-label review. |
| `docs/BUYER-PORTAL-PAYMENT-LIFECYCLE.md` | Seller-owned suborders, independent UPI status, COD, UTR, seller confirmation, 24-hour expiry, refunds and issue handling. | Preserve the payment state machine and exact payer/payee boundaries. |
| `src/components/Buyer/OrderTrackingPage.tsx` | Hosts payment, issue, return and adjustment panels (source inventory). | A completed purchase still needs clear next steps, delivery and support status. |

### 3.5 Daily Help booking

| Evidence | What the source does today | UX observations |
|---|---|---|
| `src/services/domains/dailyHelpApi.ts:5-45` | Reads services and availability; creates a booking; errors are propagated. | Booking errors are not a payment failure; do not conflate with grocery checkout. |
| `docs/DAILY-HELP-END-TO-END.md:78-80,198-242` | Booking locks/revalidates availability, snapshots hourly rate and estimated total, assigns professional on the selected-slot path. | Show service, requested duration, hourly rate and estimated total before confirmation. |
| `docs/DAILY-HELP-END-TO-END.md:18,236-244` | Online payment/escrow is explicitly not an implemented feature; response includes price snapshot and booking details. | Do not add payment CTA, fee, subscription or payout to Daily Help. |

### 3.6 Seller commercial revenue and billing (PR #458)

| Evidence | What the source does today | UX observations |
|---|---|---|
| `src/components/Seller/SellerBillingWorkspace.tsx:8-16` | Loads billing, handles refresh, PDF download and top-up submission. | One component owns transport, state, parsing and presentation; `any` appears in the billing DTO and helpers. |
| `SellerBillingWorkspace.tsx:17-24` | Header, refresh, error/success and seven metric cards; seller-direct money and prepaid rules are explained. | Metrics compete equally; lead with “amount due” and “available credit”, then supporting totals. |
| `SellerBillingWorkspace.tsx:25-32` | Top-up form with amount, method, UTR and optional note. | Payment instructions are described as admin-shared, but no instruction/QR management exists yet. Do not invent destination details. |
| `SellerBillingWorkspace.tsx:34-37` | Charges, top-up history and monthly invoices are rendered in long sections. | Dense inline markup and multiple ledgers make it difficult to scan. |
| `src/features/seller/SellerPortal.tsx:24-26` | Seller workspace tabs include overview, inventory, orders, add, discounts, chats, payments, returns, complaints, purchase, billing and settings. | Navigation is extensive; mobile selector and existing shared navigation should be reused. |

## 4. Funnel analysis and measurement gaps

No analytics provider, consent state, event schema, or usable aggregate funnel report was verified in the inspected source set. LocalStorage-backed favourites/recent items are product convenience state, not funnel analytics. No production or staging analytics data was accessed.

| Funnel | Primary KPI | Code-visible friction hypothesis | Not measured |
|---|---|---|---|
| Seller onboarding → first listing | Application completion; listing saved; listing-to-first-sale | Long form fields, unclear price/MRP/discount relationship, no visible preview before save | Time to first listing, validation retries, save failures, time to first sale |
| Listing → buyer discovery | Search-to-product-detail rate; product-detail-to-add rate | Many catalogue shelves and competing card actions | Search no-results, product impressions, seller/locality selection |
| Bargain → agreed price | Offer-to-response; accepted-offer-to-cart rate | Pending offer and catalogue price may be confused | Offer sent/accepted/rejected/expired; time to response |
| Cart → checkout | Cart-to-checkout rate | Cart threshold banner and repeated savings/discount information may distract from final payable | Cart opens, checkout starts, cart value, coupon error, removal |
| Checkout → order | Checkout completion; order creation success | Long form, payment-options loading/error, address requirement, seller availability constraints | Step transitions, address failure, payment option failure, submit failure |
| UPI → seller confirmation | UTR submit success; seller confirmation rate | Multiple seller obligations and manual UTR flow; users may mistake app return for success | Payment method choice, intent open, UTR submitted, seller confirmation latency |
| Daily Help browse → booking | Availability search-to-booking rate | Slot/date/duration/rate comprehension and availability errors | Search, slot selection, booking conflict, cancel reason |
| Seller order → fulfilment | Acceptance time; delivered order rate | Seller task load, issue handling and order charge visibility | Order view, accept, ready, completion, issue resolution |
| Seller charges → payment/top-up | Invoice viewed; top-up submitted; verified; overdue | Billing metrics and charge ledgers are dense | Invoice view/download, top-up form validation, verification time |

### Privacy-safe funnel proposal (not implemented)

Only after explicit approval and a separate privacy/consent review, consider coarse events:
- `catalog_search_submitted`, `product_detail_opened`, `cart_item_added`, `bargain_started`, `bargain_decision_received`
- `checkout_review_opened`, `checkout_payment_step_opened`, `checkout_submit_result`
- `seller_payment_intent_opened`, `seller_utr_submit_result`, `seller_payment_status_viewed`
- `daily_help_availability_result`, `daily_help_booking_result`
- `seller_listing_saved`, `seller_invoice_opened`, `seller_topup_submit_result`

Use event name, coarse step, result category, device class and non-reversible random session correlation only. Do **not** send name, phone, email, exact address, UPI ID, UTR, order ID, seller ID, booking ID, product free-text, note, location coordinates or payment amount. Respect consent and provide a clear opt-out. Do not add analytics SDK, event pipeline, cookies, pixels or tracking infrastructure in this PR.

## 5. External research (verified facts vs inference)

Accessed 30 November 2026. External evidence informs design patterns; it does not prove that KuraliUpdates currently has the same problem.

### Mobile checkout and payment

- Baymard's mobile checkout research reports that mobile keyboards and limited viewport height reduce page overview; it recommends labels that remain understandable out of context, labels above fields, avoiding split fields and placing help beside the field. [Baymard — 6 Mobile Checkout Usability Considerations](https://baymard.com/research-articles/mobile-checkout) (published 1 October 2013; accessed 30 November 2026).
- Baymard's 2025 checkout update says 63% of benchmarked mobile sites had mediocre-or-worse checkout UX, and recommends clear required/optional fields, adaptive error messages and explaining why phone numbers are needed. [Baymard — Checkout UX Best Practices 2025](https://baymard.com/blog/current-state-of-checkout-ux%C2%A0) (updated 25 November 2025; accessed 30 November 2026).
- NPCI's UPI FAQ says a merchant must partner with an acquiring bank to enable UPI, and lists QR, Intent, application-based and Collect integration modes. It explains that merchant payment confirmation and bank-side processes are distinct from merely returning to a website. [NPCI — UPI FAQs](https://www.npci.org.in/what-we-do/upi/faqs) (accessed 30 November 2026).
- NPCI circular OC 190 reiterates online merchant visibility and the move to intent/dynamic QR rather than Collect for relevant online merchant contexts. KuraliUpdates currently documents seller-direct UPI intent and seller confirmation; this is not evidence of an acquiring-bank integration. [NPCI — OC 190 PDF](https://www.npci.org.in/uploads/UPI_OC_190_FY_23_24_Reiteration_of_compliance_to_OC_163_OC_163_A_and_OC_100_f3f20e12b6.pdf) (accessed 30 November 2026).

**Inference for KuraliUpdates:** keep the UPI payee, exact seller amount and pending/confirmed state together; make the “seller must confirm” step unmissable; never call an intent return or submitted UTR a completed payment.

### Seller onboarding and product listing

- Amazon India says a listing contains category, brand, features/specifications, images and price; its guidance supports matching an existing catalogue product or creating a new listing. It says accurate, complete product detail helps customers decide. [Amazon Seller India — List your products](https://sell.amazon.in/sell-online/list-your-products) (accessed 30 November 2026).
- Amazon's image guidance says product images help customers assess products accurately and reduce returns due to mismatched expectations. [Amazon Seller Central India — Product image guide](https://sellercentral.amazon.in/help/hub/reference/external/G1881?mons_sel_locale=en_IN) (accessed 30 November 2026).
- Blinkit's Seller Hub describes three broad steps: register, create product listing, ship; it advertises listing/inventory management, pricing control and learning resources. [Blinkit — Sell Online](https://seller.blinkit.com/onboarding) (accessed 30 November 2026).
- Flipkart's marketplace developer documentation distinguishes product catalogue data from a seller's listing and says listing management covers stock, price and dispatch SLA. [Flipkart Seller Platform — Overview](https://seller.flipkart.com/api-docs/FMPlatOverview.html) (accessed 30 November 2026).

**Inference for KuraliUpdates:** reduce seller cognitive load by separating the minimum sale-critical fields from optional detail, explaining MRP vs seller price vs discount, previewing the customer-facing price and keeping inventory editing reachable. Do not add barcode scanning, bulk upload or AI invoice ingestion as part of this UI-only PR.

### Bargaining, fee transparency and trust

- The existing project bargain flow correctly distinguishes pending from accepted negotiated price; the basket states that a pending bargain does not reduce the catalogue price (`CartDrawer.tsx:194-208`). Preserve this explicit truth.
- Baymard's mobile form research emphasizes that total order cost and delivery option cost should be visible for comparison. [Baymard — State of Mobile Checkout & Form Usability](https://baymard.com/research-articles/mobile-ecommerce-checkout-forms) (accessed 30 November 2026).
- NPCI's UPI guidance identifies acquiring-bank participation for merchant UPI and multiple integration modes; the project should continue to identify the seller as payee and avoid presenting its own app as a bank verifier. [NPCI — UPI FAQs](https://www.npci.org.in/what-we-do/upi/faqs) (accessed 30 November 2026).

**Inference:** item subtotal, discounts, delivery fee, pickup consequence, per-seller payable and who receives the payment should be visible before the buyer commits. The user must actively select coupons or optional extras.

### Accessibility and performance

- WCAG 2.2 is the normative W3C standard. Relevant criteria include labels/instructions, error identification, focus visible/not obscured, contrast, reflow and minimum target size (AA 2.5.8 is 24 CSS px minimum with exceptions; the project requirement is stricter at 44px). [W3C — WCAG 2.2](https://www.w3.org/TR/wcag/) (accessed 30 November 2026).
- Google recommends Core Web Vitals “good” thresholds at the 75th percentile: LCP ≤2.5s, INP ≤200ms and CLS ≤0.1. [Google web.dev — Core Web Vitals thresholds](https://web.dev/articles/defining-core-web-vitals-thresholds) (updated 7 May 2025; accessed 30 November 2026).

**Inference:** avoid new runtime dependencies and heavy animation; preserve existing lazy route loading; keep checkout layout stable; reserve space for images and async states; validate focus and touch targets on 360px/390px/430px widths.

## 6. Competitor / pattern scan

This is a public pattern scan, not a hands-on usability test of logged-in products. No protected assets, screenshots, copy or brand styles are copied.

| Product | Verified public pattern | Adopt | Avoid / not applicable |
|---|---|---|---|
| Blinkit Seller Hub | Self-serve seller onboarding; registration → listing → fulfilment; listing control and seller learning resources. [Source](https://seller.blinkit.com/onboarding) | A simple step sequence, inline guidance and clear seller help. | Enterprise-scale inventory and fulfilment assumptions for a small local shop. |
| Swiggy Instamart | Separates “become a seller/brand” from “franchise partner” and property partner routes. [Source](https://www.swiggy.com/instamart-partner) | Clearly separate seller and operational partner jobs. | Combining seller product management with delivery-agent or franchise workflows. |
| Amazon India Seller | Match an existing catalogue item or create a new listing; emphasize accurate title, images, features and price. [Source](https://sell.amazon.in/sell-online/list-your-products) | Minimum viable listing first, optional richer detail later, accurate images and price preview. | Long marketplace attribute schemas for local grocery sellers. |
| Flipkart Seller Platform | Separates product catalogue from seller listing; listing controls stock, price and dispatch data. [Source](https://seller.flipkart.com/api-docs/FMPlatOverview.html) | Keep product identity, seller offer, stock and price concepts distinct. | Bulk catalogue/warehouse complexity where the local seller needs quick edits. |

## 7. Legal and ethical design review (not legal advice)

### CCPA Dark Patterns Guidelines, 2023

The official Gazette notification is dated 30 November 2023 and says the guidelines apply to platforms systematically offering goods or services in India, advertisers and sellers; it prohibits specified dark patterns. [Official Gazette PDF](https://egazette.gov.in/WriteReadData/2023/250339.pdf) (accessed 30 November 2026). CCPA's official guideline listing also publishes the 2023 guidelines. [CCPA Guidelines](https://ccpa.doca.gov.in/guidelines) (accessed 30 November 2026).

Design controls applied to this PR:
- No hidden fee, drip pricing or total that increases only at the final step.
- No preselected coupon, paid placement, add-on, donation or subscription.
- No false urgency, false stock scarcity, fabricated popularity or countdown.
- No confirm-shaming, trick wording, forced action or repeated nagging.
- Clearly label paid/sponsored placement if introduced later; no paid placement is added in this PR.
- Show discounts and their calculation without double-counting savings; show actual delivery fee before order placement.
- Bargain pending status must not be represented as an accepted discount.
- Subscription terms and recurring charges must be explicit before opt-in; no new subscription enrollment is added.

### DPDP Act 2023 and Rules 2025

The official Act states that commencement is by Gazette notification and can be phased; section 6 describes consent as free, specific, informed, unconditional and unambiguous, and the Act provides notice, purpose and rights requirements. [MeitY — Digital Personal Data Protection Act, 2023](https://www.meity.gov.in/static/uploads/2024/02/Digital-Personal-Data-Protection-Act-2023.pdf) (accessed 30 November 2026). The 13 November 2025 commencement notification phases provisions over immediate, one-year and eighteen-month dates. [Official Gazette — DPDP commencement notification G.S.R. 843(E)](https://egazette.gov.in/WriteReadData/2025/267647.pdf) (accessed 30 November 2026). The DPDP Rules, 2025 have their own phased commencement in G.S.R. 846(E). [Official Gazette — DPDP Rules, 2025](https://egazette.gov.in/WriteReadData/2025/267650.pdf) (accessed 30 November 2026).

Design controls:
- Do not introduce analytics, pixels or third-party tracking in this PR.
- No PII, exact addresses, phone/email, UPI IDs, UTRs, order IDs or free-text notes in proposed funnel events.
- No marketing opt-in is bundled with checkout or booking.
- Keep consent/notice language distinct from necessary transactional fields.
- Legal counsel must confirm applicable phased commencement, existing lawful processing grounds, notices, retention and rights implementation before launch.

**No claim of legal compliance is made.** The above is a product-design risk checklist only; legal review is required.

## 8. Ranked UX problem hypotheses

Scoring: Revenue impact (1–5) × frequency (1–5) × effort (1–5, lower is better). Priority score = impact × frequency ÷ effort. Scores are triage hypotheses, not measured performance.

| Rank | Problem / evidence | Hypothesis | Impact | Frequency | Effort | Priority | Success measure |
|---:|---|---|---:|---:|---:|---:|---|
| 1 | Cart/checkout cost explanation is split across threshold banner, discount/savings rows and delivery line (`CartDrawer.tsx:107-129,335-399`; `CheckoutModal.tsx:288-324`). | A single consistent, clear bill hierarchy will reduce checkout uncertainty without hiding charges. | 5 | 5 | 2 | 12.5 | Synthetic task completion; comprehension test correctly identifies item subtotal, discount, delivery fee and final payable. |
| 2 | Seller billing page has seven peer-level metrics and dense multi-ledger sections (`SellerBillingWorkspace.tsx:17-37`). | Lead with payable/credit and progressively disclose ledger detail to improve seller understanding and top-up completion. | 5 | 3 | 2 | 7.5 | Seller can identify current payable/credit and submit a synthetic top-up without help. |
| 3 | Seller listing form is orchestrated in a broad portal; product model has many fields (`SellerPortal.tsx:39-88`). | Group fields into identity, price and stock with a customer preview to reduce listing errors and time. | 5 | 4 | 3 | 6.7 | Synthetic seller creates a valid product with fewer backtracks; no change to validation/API payload. |
| 4 | Checkout's payment options load asynchronously and have an error state; payment choice depends on all sellers (`CheckoutModal.tsx:64-92,222-260`). | Explain multi-seller payment constraints and preserve the retry/error state near the choice. | 5 | 3 | 3 | 5.0 | Synthetic buyer explains payee and per-seller payment obligation before order. |
| 5 | Buyer payment panel has no explicit loading UI and returns null on empty/no-error (`BuyerSellerPaymentPanel.tsx:20-31,53-60`). | Explicit loading/empty/error feedback will reduce uncertainty after order placement. | 4 | 3 | 2 | 6.0 | Fake API tests for loading, empty, failure, retry and seller-confirmed states. |
| 6 | Daily Help flow snapshots hourly rate and estimated total but has no payment; service UI needs price-duration hierarchy (`DAILY-HELP-END-TO-END.md:78-80,236-242`). | A pre-booking cost summary will reduce price surprises and booking mistakes. | 4 | 3 | 3 | 4.0 | Synthetic booking comprehension; displayed total equals existing snapshot value. |
| 7 | Bargain status appears in cart but not all surfaces are confirmed consistent (`CartDrawer.tsx:194-208`). | Repeating the same state language in product detail and basket prevents an unaccepted offer being mistaken for final price. | 3 | 3 | 2 | 4.5 | State matrix tests; pending offers never appear as discounted payable. |

## 9. Measurement and baseline limits

- No local checkout/build was available through the GitHub connector; no local browser profile or Lighthouse run was performed.
- The repository's package scripts define multiple portal builds; this research does not claim a measured bundle size. Record exact before/after CI artifact sizes in implementation verification if the workflow exposes them; otherwise state “not measured”.
- No field Core Web Vitals data, funnel analytics or production user recordings were accessed.
- No production/staging mutation or test transaction was performed.
- Before/after comparison will use source-contract/unit tests, exact-head CI, synthetic task walkthroughs, viewport screenshots or detailed descriptions, and static bundle output from CI if available.

## 10. Recommended implementation boundary

This PR should improve existing revenue UX only:
1. Buyer cart/checkout cost hierarchy and payment responsibility copy, preserving every amount and formula.
2. Seller product form hierarchy and preview, preserving the existing payload and validation.
3. Seller billing dashboard information hierarchy and readable transaction/invoice cards, preserving API and ledger behavior.
4. Buyer seller-payment panel loading/retry/empty/status feedback, preserving all payment state transitions.
5. Daily Help pre-booking price summary only if the current component exposes the existing rate and estimated total; no payment or booking-state change.

Do not add analytics infrastructure, new dependencies, new routes, payment methods, payment backend changes, price calculations, new fee rules, seller campaign systems, AI billing, database migrations, or changes to auth/OTP/order/stock/authorization behavior.
