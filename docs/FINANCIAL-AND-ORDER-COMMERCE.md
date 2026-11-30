# Financial and order commerce — consolidated reference

> Consolidates order financial contracts, seller billing, revenue implementation and order lifecycle acceptance. Original sections are retained. CA/legal decisions and release boundaries remain explicit; no tax treatment is activated by documentation alone.



---

## Source: `ORDER-FINANCIAL-CONTRACT.md`

# Order Financial Contract — G1

**Status (1 December 2026):** The G1 vocabulary, party-role and approval contract remains canonical. Its original G1 milestone was contract/DTO-only; subsequent runtime implementation is now merged in PRs #463, #467, #470 and #471. This document's historical §10 G1 scope must not be read as the current system status.  
**Runtime implementation:** Immutable snapshots/calculation (PR #463), buyer/seller financial projections (PR #467), admin reconciliation/statements (PR #470), and reports/refunds/credit notes/prepaid restoration (PR #471).  
**Release boundary:** V67/V68 application to Oracle is not established by merge. Tax/fee activation and statutory GST behavior remain disabled pending explicit CA/legal approval.

## 1. Non-negotiable accounting boundary

- Buyer product funds remain seller-direct. KuraliUpdates does not collect, escrow, net or auto-debit buyer product payments.
- Product GST belongs to the seller's product supply and is not KU revenue.
- KU commission revenue is commission excluding GST. GST on commission is a separate liability component.
- Buyer platform fee and seller platform fee are distinct charge codes, payers, owners, rules and ledger mappings.
- Delivery supplier, collector, beneficiary and revenue-recognition treatment remain unresolved until the delivery contract and CA decision are recorded.
- Missing, unapproved, ineffective or disabled configuration is never treated as zero-rated, exempt or a zero fee. It remains UNCONFIGURED/UNRESOLVED and cannot activate a new charge or statutory invoice.
- Backend is the sole financial authority. Browser totals, rates, tax flags, seller IDs and rule IDs are not authoritative.
- Order snapshots are immutable. Post-order changes are linked append-only adjustments, reversals, credits/debits or void/reissue documents. Never rewrite the original snapshot.
- All money uses BigDecimal. INR scale is 2; no floating-point financial arithmetic.
- This contract does not certify GST registration, HSN/SAC, supplier identity, place of supply, taxability or statutory applicability.

## 2. Component vocabulary

### 2.1 Persisted component types

These values intentionally match the current V67 `ORDER_FINANCIAL_COMPONENTS.COMPONENT_TYPE` constraint:

`PRODUCT_LINE`, `BILL_DISCOUNT`, `COUPON_DISCOUNT`, `BUYER_DELIVERY_FEE`, `BUYER_PLATFORM_FEE`, `PRODUCT_GST`, `BUYER_SERVICE_GST`, `COMMISSION_BASIS`, `COMMISSION`, `COMMISSION_GST`, `SELLER_PLATFORM_FEE`, `SELLER_PLATFORM_FEE_GST`, `ORDER_TOTAL`.

G2 must preserve compatibility with this legacy grouping. Charge code and party attribution are separate semantic dimensions.

### 2.2 Charge codes

| Charge code | Meaning | Intended payer | Owner / beneficiary | Gate |
|---|---|---|---|---|
| PRODUCT_SALE | Product sale value | Buyer | Seller | Existing seller supply |
| PRODUCT_DISCOUNT | Seller/product discount | Funding policy | Seller | Snapshot funding source |
| COUPON_DISCOUNT | Coupon discount | Contract-defined | Contract-defined | Funding source required |
| PRODUCT_GST | Tax on seller product supply | Buyer | Seller tax liability | Seller tax; not KU revenue |
| BUYER_DELIVERY_FEE | Buyer delivery charge | Buyer | Unresolved | Supplier model pending |
| BUYER_PLATFORM_FEE | Buyer platform service | Buyer | KU only if KU is supplier | OFF/unapproved |
| BUYER_SERVICE_GST | Tax on buyer service | Buyer | Legal supplier tax liability | OFF/unapproved |
| SELLER_COMMISSION | KU commission principal | Seller | KU | Existing ledger; basis open |
| COMMISSION_GST | GST on KU commission | Seller | KU tax liability | OFF/unapproved |
| SELLER_PLATFORM_FEE | Seller-side platform charge | Seller | KU only if KU is supplier | Existing V64 rule; do not activate |
| SELLER_PLATFORM_FEE_GST | Tax on seller platform fee | Seller | Legal supplier tax liability | OFF/unapproved |
| SELLER_SUBSCRIPTION_FEE | Subscription charge | Seller | Contract-defined | Existing invoice flow |
| SELLER_AI_USAGE_FEE | Future AI usage charge | Seller | Contract-defined | No tariff/activation |
| OTHER_SELLER_CHARGE | Other approved seller charge | Seller | Contract-defined | Must have source/rule |
| SELLER_CREDIT | Credit reducing seller payable | Seller account | Seller account | Linked source/reason |
| COMMISSION_REVERSAL | Commission principal reversal | KU credit to seller account | Reverses KU revenue | Append-only |
| COMMISSION_GST_REVERSAL | Commission GST reversal | KU credit/tax adjustment | KU tax liability | CA policy open |
| SELLER_PLATFORM_FEE_REVERSAL | Seller fee reversal | KU credit to seller | Contract-defined | Policy open |
| BUYER_SERVICE_FEE_REVERSAL | Buyer service fee refund/credit | Buyer | Original supplier | Policy open |
| PRODUCT_GST_REVERSAL | Product GST adjustment | Seller-funded refund path | Seller tax liability | Seller refund semantics retained |
| DELIVERY_PROVIDER_PAYABLE | Delivery supplier payable | Contract-defined | Delivery provider | Supplier model pending |
| VERIFIED_SELLER_PAYMENT | External seller payment verified by KU | Seller | KU | Existing verified transfer flow |
| PREPAID_ALLOCATION | Application of verified prepaid credit | Seller account | KU receivable settlement | Existing allocation system |
| CREDIT_NOTE / DEBIT_NOTE | Immutable invoice/account correction | Seller account | Linked invoice/account | V66 credit-note base; debit-note extension TBD |
| ORDER_TOTAL | Buyer payable | Buyer pays seller directly | Seller | Not KU receivable |

Charge-code ownership is not a substitute for recording actual payer, supplier, collector and beneficiary on the transaction.

### 2.3 Party roles

Java contract enums separate:
- **Component owner:** SELLER, KURALI_UPDATES, DELIVERY_PROVIDER, UNRESOLVED.
- **Payer:** BUYER, SELLER, KURALI_UPDATES, DELIVERY_PROVIDER, UNRESOLVED.
- **Supplier model:** SELLER_SUPPLIED, KU_SUPPLIED, INDEPENDENT_PROVIDER, PASS_THROUGH, UNRESOLVED.
- **Collector:** SELLER, KURALI_UPDATES, DELIVERY_PROVIDER, UNRESOLVED.
- **Beneficiary:** SELLER, KURALI_UPDATES, DELIVERY_PROVIDER, GOVERNMENT, UNRESOLVED.
- **Revenue recognition:** KU_REVENUE, PROVIDER_PAYABLE, PASS_THROUGH, NOT_KU_REVENUE, UNRESOLVED.

No delivery default is inferred from the current delivery-fee collection or routing code.

## 3. Sign and accounting identities

- Positive signed amount increases a component total.
- Discounts, credits and reversals must use one consistent signed-amount/direction convention. G2 must settle the storage convention before DDL.
- Tax amounts are separate components. GST must never be folded into KU commission revenue.
- Product GST is seller tax and excluded from KU revenue.
- Buyer delivery/platform charges are buyer-side amounts; they do not become seller charges without a separate seller contract/rule.
- Seller charges are payable to KU separately. Do not say “deducted from earnings” unless a real settlement transaction exists.

Required identities:

`productGross = productTaxableValueAfterDiscount + productGST`

`buyerServiceGross = deliveryFee + buyerPlatformFee + otherBuyerServiceFees + applicableServiceGST`

`buyerPayable = productGross + buyerServiceGross`

`sellerKUCharges = commissionBase + commissionGST + sellerPlatformFeeBase + sellerPlatformFeeGST + otherApprovedSellerCharges - sellerCredits`

`KUCommissionRevenue = commissionBase` (excluding GST)

`KUCommissionGSTLiability = commissionGST`

`sellerOutstanding = invoicedSellerCharges - verifiedPayments - prepaidAllocations - creditNotes`

Account reconciliation must not subtract a payment/prepaid allocation both at source-charge and invoice level. Delivery recognition remains conditional on the approved supplier arrangement.

## 4. Rounding and allocation

| Concern | Contract |
|---|---|
| Currency | INR |
| Money scale | 2 decimal places |
| Money rounding | HALF_UP |
| Rate scale | 4 decimal places in contract; check each existing DB precision |
| Order-level discount allocation | Proportional over eligible lines using largest remainder |
| Tie-break | Stable source reference (order item ID) ascending |
| Reconciliation | Components sum exactly to the paise and group totals equal authoritative order total |
| Tax split | Store components separately; tax treatment remains rule/CA-driven |
| Floating point | Prohibited |

Allocation is deterministic and independent of database retrieval order. G3 must test zero/negative basis, discounts exceeding eligible basis, equal remainders, multiple sellers, pickup and paise residuals. The eligible discount base remains subject to the approved commercial/tax policy.

## 5. Rule lifecycle and audit

Lifecycle: `DRAFT → PENDING_APPROVAL → APPROVED → ACTIVE`; alternate states are REJECTED, REVOKED and EXPIRED.

- Drafts start disabled and unapproved.
- Authoring and approval are separate operations. Actor IDs are derived server-side, never accepted as authority from a request.
- An author cannot approve their own rule.
- Approval requires approver, timestamp, reason and evidence reference.
- Approved does not mean active: activation is separate and requires a complete, effective, unambiguous rule.
- Missing, overlapping or ambiguous active rules fail closed.
- New versions/effective periods are created for changes; historical snapshots remain unchanged.
- Audit fields: immutable ID, status, enabled, createdBy/At, changeReason, evidenceReference, approvedBy/At, effectiveFrom/To, updatedBy/At.
- No raw GSTIN, bank detail, proof bytes or sensitive document is placed in audit logs.

## 6. Configuration contracts

### GST tax rule
`taxCategoryCode`, `chargeCode`, `supplyType`, `taxApplicability`, optional `taxRate`, `priceMode`, `jurisdictionMode`, optional `taxComponentSplit`, `classificationCode` (HSN/SAC as applicable), effective dates, change reason and evidence reference. An incomplete draft may omit rate/split but cannot be approved or activated.

### Buyer platform-fee rule
`scope`, `scopeReference`, `feeModel` (FIXED/PERCENTAGE/TIERED/UNCONFIGURED), `feeValue`, optional tiers, `basis`, `taxCategoryCode`, effective dates, reason and evidence. This is separate from V64 seller platform fee. V67 currently persists only FIXED/PERCENTAGE and lacks scope, basis, tiers and tax category; G2 must design any extension explicitly.

### KU legal/tax profile
`legalEntityName`, `registrationStatus`, `gstin`, `registeredAddress`, `stateCode`, `invoiceSeriesPrefix`, `commissionSacCode`, `buyerPlatformFeeSacCode`, `sellerPlatformFeeSacCode`, `deliverySacCode`, `eInvoiceAssessment`, `eWayBillAssessment`, effective dates and evidence.

### Seller tax profile
`taxRegime`, `gstin`, `legalName`, `registeredAddress`, `stateCode`, `placeOfSupply`, `verificationStatus`, effective dates and evidence. V66 already contains seller tax regime/GSTIN/place-of-supply and approval groundwork; G2 extends only fields proven missing.

### Delivery financial classification
`supplierModel`, `collector`, `beneficiary`, `revenueRecognition`, `deliveryPriceMode`, `supplierReference`, `serviceTaxCategoryCode`, `serviceClassificationCode`, effective dates and approval evidence. This links to, but does not duplicate, operational Delivery pricing.

### Feature flags
All are false by default and must be visible in Admin: BUYER_PRODUCT_GST_DISPLAY, BUYER_PLATFORM_FEE, BUYER_SERVICE_GST, COMMISSION_GST, SELLER_PLATFORM_FEE_GST, STATUTORY_TAX_INVOICE, INVOICE_EMAIL_DELIVERY, FINANCIAL_RULE_MUTATIONS. G1 defines only the contract; no runtime flag service is added.

## 7. Invoice document vocabulary

- COMMERCIAL_STATEMENT: informational statement, not a statutory tax invoice.
- TAX_INVOICE: statutory invoice; disabled until supplier, registration, classification, place of supply, series and tax components are CA-approved.
- CREDIT_NOTE / DEBIT_NOTE: immutable correction linked to original invoice/source.
- RECEIPT: payment evidence; does not itself establish tax invoice status.
- UNCLASSIFIED: no statutory claim.

Existing PDF remains a pre-tax accounting statement until statutory invoice approval and implementation. Issued documents are immutable.

## 8. Twelve open CA/business decisions mapped to fields

All remain OPEN; the fields below represent the decision and do not answer it.

| # | Decision | Configuration fields |
|---:|---|---|
| 1 | Product catalogue price inclusive/exclusive; can sellers differ? | `productPriceMode`, `productPriceModeScope` (PRODUCT/SELLER/SELLER_DEFAULT) |
| 2 | KU GST registration, legal issuer and exact GSTIN | `registrationStatus`, `legalEntityName`, `gstin`, `registeredAddress`, `stateCode` |
| 3 | SAC/supply classification for commission/platform services | `commissionSacCode`, `buyerPlatformFeeSacCode`, `sellerPlatformFeeSacCode`, `deliverySacCode`, `supplyType` |
| 4 | Buyer platform fee GST treatment | `taxApplicability`, `taxCategoryCode`, BUYER_PLATFORM_FEE tax rule |
| 5 | Delivery supplier/principal/pass-through | `supplierModel`, `collector`, `beneficiary`, `revenueRecognition`, `supplierReference` |
| 6 | Delivery fee GST included or added separately | `deliveryPriceMode`, `priceMode`, `serviceTaxCategoryCode` |
| 7 | Commission basis | `commissionBasis`: DISCOUNTED_PRODUCT_TAXABLE_VALUE / PRE_DISCOUNT_PRODUCT_VALUE / CONTRACT_DEFINED / UNCONFIGURED |
| 8 | Seller platform fee taxability and invoice issuer | `sellerPlatformFeeTaxApplicability`, `sellerPlatformFeeSacCode`, `sellerPlatformFeeInvoiceIssuer` |
| 9 | Seller GSTIN/place-of-supply fields required | `gstin`, `stateCode`, `placeOfSupply`, `sellerTaxProfileRequiredFields`, `verificationStatus` |
| 10 | Commercial statement vs statutory tax invoice | `invoiceDocumentType`, `invoiceIssuer`, `statutoryInvoiceEnabled`, `invoiceSeriesPrefix` |
| 11 | E-invoice/e-way-bill applicability | `eInvoiceAssessment`, `eWayBillAssessment`, `assessmentEvidenceReference` |
| 12 | Refund/cancellation/partial-return tax treatment | `productTaxReversalPolicy`, `commissionTaxReversalPolicy`, `buyerServiceTaxReversalPolicy`, `sellerPlatformFeeTaxReversalPolicy` |

Each decision requires a status, accountable approver, evidence reference and effective date before the related production feature can be enabled.

## 9. G1 source/schema compatibility notes

Source already contains V67 `GST_TAX_RULES`, `KU_FINANCIAL_TAX_PROFILE`, `BUYER_PLATFORM_FEE_RULES`, `DELIVERY_FINANCIAL_CLASSIFICATION`, `ORDER_FINANCIAL_SNAPSHOTS` and `ORDER_FINANCIAL_COMPONENTS`. V66 contains seller tax profile, invoice headers/lines, credit notes and billing notice outbox.

G2 must compare exact source/deployed DDL and add only proven gaps, potentially including:
- charge code, owner, payer, supplier/collector/beneficiary and source reference on components;
- tax applicability, classification, tax split and approval evidence on rules;
- buyer fee scope, basis, tax category and tier support;
- KU/seller legal address, state, effective version and verification evidence;
- delivery collector, beneficiary, revenue recognition and price mode;
- invoice document type, issuer and tax-component/source linkage;
- separate author/approver audit evidence;
- feature flag persistence/read contract if no existing owner exists.

V67 buyer platform fee check constraint permits only FIXED/PERCENTAGE. TIERED is vocabulary only until G2 explicitly extends and tests the schema. V67 commission basis status includes UNCONFIGURED/TAX_EXCLUSIVE/NOT_APPLICABLE; current captured legacy arithmetic is not an approved tax-exclusive basis until decision #7 is approved.

## 10. G1 scope

Delivered: contract document, Java enums/value records, draft request/response DTOs, disabled feature-flag contract and contract tests.

Not delivered: migration, JPA entities/repositories, services/resolvers, calculation, snapshot writes, controllers/routes, frontend, invoice/email worker, activation, backfill or shared-environment change.



---

## Source: `SELLER-BILLING-COMPLETION.md`

# Seller billing and reconciliation — functional reference

**Status (1 December 2026):** PR1–PR4 financial capabilities are merged (#463, #467, #470, #471). This document retains billing operations and implementation boundaries. Where earlier notes below say reconciliation, credit-note balance adjustment or prepaid restoration are future work, the later PR3/PR4 sections supersede those historical statements. V67/V68 are source migrations; Oracle application is not verified.

## Implemented in this PR
- Private seller top-up proof storage in Oracle BLOB with PDF/JPEG/PNG signature checks, 5 MiB limit, SHA-256 digest and seller ownership scoping.
- Admin-managed UPI/bank payment instructions. New records are inactive unless explicitly enabled; sellers can read active instructions only.
- Top-up review states for information requests and seller resubmission, while preserving the existing PENDING/VERIFIED/REJECTED status contract.
- Auditable admin prepaid credit/debit adjustments, with mandatory reason, actor, ledger reference and a guard against negative prepaid balances.
- Separate invoice credit-note records. Original issued invoices are not rewritten.
- Tax profile schema defaults to unapproved.
- Seller campaign definitions default to DRAFT and are not connected to checkout price calculations.
- AI usage ledger records idempotent request IDs and quantities without assigning a tariff.
- Billing notification outbox supports idempotent event keys and retry scheduling.

## Explicitly gated / not activated
- No UPI/bank coordinates are seeded. Admin must enter and verify company-owned payment instructions.
- No GST rate or tax amount is inferred. CA approval is required before tax computation or GST invoice claims.
- Campaign definitions do not affect buyer checkout until checkout pricing snapshots and applies a reviewed campaign.
- AI usage metering has no tariff and is not yet invoiced.
- Outbox persistence does not mean email/SMS delivery; a provider worker and delivery verification are still required.
- PR4 implements idempotent invoice credit notes, net outstanding recalculation and append-only restoration of prepaid amounts previously allocated to the credited invoice. Admin reconciliation/reporting and seller-period statement workflows are implemented in PR3/PR4. Do not rewrite original invoices or allocation rows.
- Seller UI now displays active company payment instructions, uploads payment proof, and supports seller resubmission when information is requested.
- Admin UI now manages company payment instructions, lists/downloads private proofs, requests additional information, records prepaid adjustments, and issues separate credit notes.
- Admin proof download is access-controlled and sent as an attachment with `Cache-Control: no-store`. Malware scanning and safe inline preview are not included; downloaded proof must be independently verified.
- Credit notes remain separate records; they do not reduce issued invoice balances or allocate to future invoices until a reviewed reconciliation workflow is implemented.
- Tax profile, campaign and AI usage tables are foundations, not end-to-end monetization features.

## Migration and rollout
- Additive Flyway migration V66.
- Do not apply V66 to shared staging or production without explicit repository-owner approval.
- Validate Oracle DDL, BLOB round trips, locking, duplicate requests and transaction rollback on an isolated schema before shared staging rollout. CI compile/tests are not a substitute for Oracle acceptance.
- No company payment coordinates are populated by code. Admin activation is an explicit manual step after independent verification.

## G1 financial contract checkpoint

See [Order Financial Contract](ORDER-FINANCIAL-CONTRACT.md) for charge separation, approval metadata, rounding, invoice document types, disabled flags and twelve open CA/business decisions. Existing seller-direct payment, prepaid top-up, invoice and proof flows are unchanged. Product GST remains seller tax; commission GST remains separate from KU commission revenue; seller platform fee remains distinct from buyer platform fee. No endpoint or billing behavior is added in G1.

## PR3 implementation checkpoint — seller reconciliation and selected-period statements

- Admin-only seller directory search and seller-scoped order reconciliation read immutable `ORDER_FINANCIAL_SNAPSHOTS`, `ORDER_FINANCIAL_COMPONENTS`, commission ledger rows and seller order charges. Order detail exposes snapshot hash, component/rule references and source ledger records.
- Admin can preview a selected seller's closed monthly statement without mutation, then issue that seller's statement. Issuance is serialized by seller row lock and protected by the existing unique `(SELLER_ID, PERIOD_START)` constraint; existing invoices are returned on replay.
- Statement source selection is bounded to the requested month. The legacy batch action now delegates to the same seller-period implementation rather than sweeping every older unbilled source into the selected month.
- The PDF remains explicitly a **commercial seller billing statement, not a GST/tax invoice**. No GST rate, taxability, statutory invoice status or new charge is inferred. Seller-direct customer payment is unchanged.
- Invoice issuance writes an idempotent `SELLER_INVOICE_ISSUED` outbox event. Repository audit found no email provider worker or verified provider configuration; the event therefore remains `PENDING`, and the API/UI explicitly report that email has **not** been sent. No delivery success is claimed.
- No new migration, Oracle operation, staging mutation or deployment is included. Tax activation and statutory invoice issuance remain disabled pending CA/legal approval.


### PR3 tax and delivery clarification

The statement preview and PDF report tax as **not assessed**, not as a zero tax rate or exemption. The legacy invoice header stores a numeric `TAX_AMOUNT` field, but its default zero is not a legal/tax determination. The commercial statement is pre-tax and must not be represented as a statutory GST invoice. The invoice outbox event remains pending; no email has been sent or verified.


### PR4 reporting, reversal and prepaid restoration checkpoint

- Admin financial report separates product GMV, KU net commission revenue, seller platform charges, invoices billed/paid, issued credit notes, outstanding after credits, verified seller top-ups, prepaid allocations/restorations and seller-reported refunds.
- Product GST remains seller tax and is excluded from KU revenue. Buyer platform-fee and delivery revenue recognition remain unresolved pending approved supplier/tax classification. Unassessed tax is never reported as zero-rated/exempt.
- Confirmed seller return refunds append commission reversal rows. Unavailable-item refund completion also appends a proportional commission reversal using only the removed product value; delivery-fee refund is excluded from commission basis. Reversal references are idempotent and cumulative reversal is capped at original commission.
- Admin credit-note issuance requires an idempotency key. It restores only prepaid amounts previously allocated to that invoice, through linked append-only prepaid CREDIT entries. Invoice paid amount and outstanding are reconciled after restoration; issued credit notes are deducted from net outstanding and future prepaid allocation.
- Seller-reported external refunds remain labelled as seller-reported, not independently verified. Admin-recorded provider references are also not independently verified by KU and are not KU cash outflow. Buyer-to-seller payments remain direct.
- Admin refunds require an explicit product-only commission basis (enter zero only for delivery/other-only refunds), bounded by the order's captured commission basis. Historical admin refunds with NULL basis remain unknown and block further product refund requests until reconciled. Admin and seller refund workflows lock the order and reject overlapping open/recorded refund paths.
- V68 is included as an additive migration for nullable admin-refund product commission basis. It has not been applied to staging/production; no tax activation or deployment-side database operation is included.


### PR4 reversal timing and seller platform-fee boundary

- For unavailable-item refunds completed before commission accrual, the first commission accrual subtracts the seller-reported removed product value from the captured net basis. If commission was already accrued, a linked proportional reversal is appended instead. This prevents both missed reversals and double reversal.
- Percentage seller platform-fee basis is reduced for unavailable-item refunds completed before charge accrual. The existing V64 charge table only permits non-negative `PLATFORM_FEE` rows and has no reversal source. No post-accrual seller platform-fee reversal is inferred; that remains subject to an approved commercial policy and a future append-only schema design. Admin invoice credit notes remain the correction route for already-billed seller charges.


### PR4 admin refund timing

New admin order refund requests require an explicit product-only `COMMISSION_REFUND_BASIS` in V68. Admins enter the product amount excluding GST and delivery; delivery/other-only refunds explicitly use zero. Blank basis is rejected. Requests are serialized on the order and blocked while seller returns/adjustment refunds are already open; seller return/adjustment creation is also blocked while an admin refund is open. On processing, an existing commission accrual receives a linked reversal. If processing happens before commission accrual, the first later accrual subtracts the stored basis. This avoids both missed and duplicate commission reversals. The external payment-provider refund remains an admin-recorded event; KU does not claim to verify the provider transaction independently.



---

## Source: `SELLER-REVENUE-BILLING-IMPLEMENTATION-PLAN.md`

# KuraliUpdates — Order Financial Transparency, GST & Seller Billing

**Document role:** Maintained financial-domain implementation and operational reference. PR1–PR4 are complete and merged; remaining work is release validation and explicitly gated accounting/provider decisions, not reimplementation of those PRs.

**Document status:** Authoritative implementation specification  
**Baseline audited:** `main` at merged PR #461 commit `6b3321a0345d2b57ec3bef26f356bdb6865e7960`  
**Audit date:** 30 November 2026  
**Implementation mode:** Four PR workstream — PR1 (G0–G3), PR2 (G4–G5), PR3 (G6–G7), PR4 (G8–G9), delivered in reviewable commits  
**Deployment constraint:** No unvalidated Oracle migration or live tax/fee activation

> This section supersedes earlier planning statements in this file wherever they conflict. The historical implementation notes are retained below for traceability. The code audit is source-level; it is not an Oracle runtime migration validation, CA opinion, or production deployment verification.

## 1. Business objective and non-negotiable accounting rules

Deliver one consistent, server-calculated financial breakdown for every order and expose it consistently in Buyer checkout/order history, Seller order detail/billing, Admin seller reconciliation, seller invoices/statements, and revenue/GST reports.

The existing commercial model remains **seller-direct payment**:
- Buyer pays the seller directly using the existing COD or seller-direct UPI flow.
- KuraliUpdates does not collect buyer product funds, escrow them, deduct KU fees from buyer funds, or automatically debit a seller bank account.
- Seller commission/platform charges are recorded as amounts payable to KU and are settled separately through the existing verified UPI/bank-transfer/prepaid workflow.
- UI labels must say “Payable to KuraliUpdates”, “Outstanding” or “Paid to KuraliUpdates”; do not label an accrued charge as a deduction from seller proceeds unless an actual settlement transaction exists.

Accounting separation:
1. Product taxable value and product GST belong to the seller's product supply. They are not KU revenue.
2. KU commission is KU service revenue excluding GST.
3. GST on KU commission is a tax component/liability, not KU revenue.
4. Buyer-facing delivery/platform charges must be represented separately from seller-side commercial charges. Determine the legal supplier/principal-agent/pass-through treatment for delivery before classifying it as KU revenue.
5. GST on buyer-facing KU services must be shown separately where legally applicable and CA-approved.
6. Seller-side platform fees, if contractually applicable, are separate seller charges. They must not be confused with buyer platform fees.
7. No example rate (including 1%, 5% or 18%) may become a production default. Tax rates, tax codes, commission rates, fee bases and effective dates must be explicit configuration.
8. Do not retroactively recalculate historical orders after rate or seller profile changes. Persist the effective rule and calculation snapshot used at order placement.
9. A statutory GST invoice must only be issued by the legally correct supplier with CA-approved legal entity, GSTIN, SAC/HSN, place-of-supply, tax split and invoice fields. A seller statement/accounting summary is not automatically a tax invoice.

Illustrative arithmetic only (not configuration): product taxable value ₹1,000 + seller product GST ₹50; buyer delivery ₹40 + platform ₹10 + assumed service GST ₹9; buyer total ₹1,109. If seller commission is ₹10 and commission GST ₹1.80, seller payable to KU is ₹11.80, KU commission revenue is ₹10 and commission GST is ₹1.80. This example does not determine legal taxability or who supplies delivery.

## 2. Audited baseline: current code and verified gaps

### 2.1 Source inventory and findings

| Area | Audited source | Current behaviour found | Gap for this workstream |
|---|---|---|---|
| Buyer price helper | `src/entities/checkoutPricing.ts` | Item subtotal, discounts, delivery-related helpers and final total type | No product GST, buyer platform fee, service GST or tax-component model |
| Buyer checkout | `src/components/Buyer/CheckoutModal.tsx` | Displays item/checkout total and delivery fee; submits buyer/address/payment/fulfilment data | No line-by-line GST/platform fee display; client display is not a persisted tax snapshot |
| Order creation | `backend-java-spring/.../service/OrderService.java` | Reprices product items server-side; seller orders created separately; multi-seller delivery fee allocated proportionally; seller-direct payment maintained | Must create immutable financial snapshot from authoritative backend prices/rules, not client totals |
| Order entity | `backend-java-spring/.../entity/OrderEntity.java` | Stores subtotal, bill/coupon discounts, delivery fee, total, payment/fulfilment state | No dedicated product GST, buyer platform fee, service GST or full order financial snapshot fields found |
| Commission accrual | `backend-java-spring/.../service/SellerCommercialLedgerService.java` | Effective seller terms; commission accrual for paid orders; commission basis currently derives from subtotal less bill/coupon discounts; proportional reversal path exists | Confirm exact eligible order state and define tax-exclusive commission basis; add separate commission GST component without corrupting base ledger semantics |
| Seller billing API | `.../controller/SellerBillingController.java` | Seller-authenticated billing summary; reads commission ledger, seller order charges, prepaid, invoices; returns order charge rows | No normalized order-level breakdown combining product tax, buyer charges, seller charges and KU service tax |
| Seller order UI | `src/components/Seller/SellerOrdersWorkspace.tsx` | Loads `/sellers/me/billing`, groups returned ledger rows by order ID | Uses generic charge payload and does not display complete tax-aware financial statement |
| Seller billing UI | `src/components/Seller/SellerBillingWorkspace.tsx`, `SellerBillingCompletionPanel.tsx` | Billing summary, prepaid/top-ups, invoices, payment instructions/proofs and completion controls | Must add order-wise tax details and invoice links against normalized financial records |
| Admin billing | `src/components/Admin/AdminSellerBilling.tsx`, `AdminSellerBillingControls.tsx` | Top-up review, seller platform-fee rule form, all-seller monthly invoice trigger, proof/adjustment/credit-note controls | No seller selector + order reconciliation + seller-specific invoice preview/generation flow |
| Platform fee schema | V64 migration | Effective-dated seller platform-fee rule and unique seller/order charge snapshot | This is seller-side platform fee only; do not reuse it as buyer platform fee |
| Invoice schema | V65 migration | Invoice header, source-linked invoice lines, prepaid allocation | Invoice lines currently support commission, reversal and platform fee; no tax component/financial snapshot references |
| Billing completion | V66 migration | Proof BLOB, payment instructions, adjustments, credit notes, seller tax-profile groundwork, campaigns, AI usage ledger and billing notice outbox | Tax profile is not a complete tax engine; tax approval defaults off; outbox table alone does not prove a delivery worker exists |
| Invoice service | `.../service/SellerBillingInvoiceService.java` | Monthly closed-period generation for all sellers; consolidates commission/reversal/platform fee; PDF statement; tax amount currently zero | No GST calculation, no per-seller generation/preview, no tax invoice, no seller invoice email workflow verified |

### 2.2 Existing migration and billing foundation

The currently audited baseline includes:
- V63: seller prepaid wallet/top-up ledger foundation (verify exact deployed schema before migration).
- V64: `SELLER_PLATFORM_FEE_RULES` and `SELLER_ORDER_CHARGES`, effective-dated and unique per order/type.
- V65: `SELLER_BILLING_INVOICES`, `SELLER_BILLING_INVOICE_LINES`, `SELLER_BILLING_ALLOCATIONS`.
- V66: proof storage, payment instructions, billing adjustments, credit notes, tax-profile groundwork, campaign/AI usage structures and notification outbox.

Before implementation, inspect the actual Flyway history and Oracle schema. Do not infer that a migration was applied merely because its file exists in Git. Check naming/version continuity (including V57–V66 and any intervening versions) and verify current schema objects/constraints/indexes against the migration scripts.

### 2.3 Audit conclusions

- Buyer-facing delivery fee exists in order/checkout pricing. The current seller billing API explicitly excludes customer delivery fees from seller payable.
- A distinct seller-side platform-fee mechanism already exists and must remain separate from any buyer platform fee introduced here.
- Existing commission ledger and monthly invoice system must be extended, not replaced.
- Buyer checkout is currently missing the requested explicit GST/platform fee components.
- Order persistence is currently missing a complete immutable financial breakdown.
- Current monthly invoice generation iterates all sellers; Admin cannot choose one seller and inspect order-level lines before issuance.
- Existing tax profile schema is only groundwork; there is no verified complete, approved, effective-dated tax engine in the audited sources.
- A notification outbox table is present, but a functioning worker/provider delivery path and invoice email success cannot be assumed. Audit actual scheduled/worker/provider integration before implementation.
- Existing tests cover billing/prepaid workflows and UI/API source contracts. New tax, order-snapshot, seller/admin/buyer reconciliation and invoice email tests are required.

## 3. Target financial model and calculation contract

### 3.1 Required financial components

Every order snapshot must represent, where applicable:
- Item lines: product ID, seller ID, quantity, authoritative unit price, discounts, taxable value, tax category/code, GST rate and component-wise tax amount.
- Product totals: taxable subtotal, discount allocation, product GST by component/rate, product gross amount.
- Buyer service charges: delivery fee, buyer platform fee, any other disclosed fee, service taxable value, tax code/rate and service GST components.
- Buyer payable total: product gross + buyer service charge gross, with pickup/free-delivery/discount behaviour preserved.
- Seller commercial charges: commission basis, effective commission rate/model, commission base amount, GST on commission, seller-side platform fee basis/rate/amount and its applicable GST, other approved seller charges/credits.
- Seller billing: amount payable to KU, amount invoiced, amount settled/allocated, outstanding amount and status.
- KU accounting: commission revenue excluding tax, seller platform-fee revenue excluding tax, any recognised delivery/platform revenue excluding tax according to legal supply treatment, and GST liabilities separated by tax component.
- Provenance: rule IDs, tax profile versions, effective timestamps, source order ID, calculation version, currency, rounding mode, created timestamp and snapshot hash/version.

Use a normalized header + component rows or a well-defined JSON snapshot with relational keys for querying and audit. Choose after inspecting Oracle conventions and existing order item storage. A hybrid approach is acceptable: relational financial component rows as the queryable source of truth plus a canonical serialized snapshot/hash for immutable audit. Avoid storing the only source of truth in unvalidated client JSON.

### 3.2 Calculation rules

- Backend is authoritative. Ignore client-submitted fee/tax totals.
- Recalculate from locked/validated product prices, quantity, discounts, seller terms, delivery rules, buyer fee rules and approved tax profile.
- Define whether product prices are GST-inclusive or GST-exclusive per product tax profile; do not assume one convention globally.
- Allocate order-level bill/coupon discounts to item lines deterministically before calculating GST and commission basis. Preserve exact penny/paise allocation and ensure component totals sum exactly to the order total.
- Calculate tax per line/tax category and aggregate by tax code/rate; handle intra-state/inter-state components according to approved place-of-supply rules.
- Use `BigDecimal` and explicit rounding policy (2-decimal INR monetary values; tax computation precision and final rounding to be CA-approved). Never use JavaScript floating point as the financial authority.
- Commission basis must explicitly exclude product GST unless contract/CA-approved rule states otherwise. Persist commission basis, rate and amount at accrual time.
- GST on commission is a separate tax component. Do not add it into KU revenue or overwrite the commission base amount.
- Apply tax only when the relevant tax profile/rule is approved and effective. Missing or unapproved configuration must not silently guess a rate; fail closed or follow an explicitly CA-approved non-taxable/unconfigured behaviour.
- Buyer platform fee and seller platform fee are distinct charge codes, owners, ledger mappings and UI labels.
- Delivery fee classification depends on the delivery contract. Store who supplies the delivery service and whether the amount is KU revenue, a provider payable/pass-through or another arrangement.
- Pickup mode must set delivery fee and its service GST to zero only when the actual configured rule says so.
- Persist snapshots in the same transaction as order creation; retries using existing checkout idempotency keys must return the original snapshot.
- Once an order is placed, a pricing/tax-rule update must not mutate that order's snapshot.

### 3.3 Accounting identities / reconciliation equations

Define and test these equations:
- `productGross = productTaxableValueAfterDiscount + productGST`
- `buyerServiceGross = deliveryFee + buyerPlatformFee + otherBuyerServiceFees + applicableServiceGST`
- `buyerPayable = productGross + buyerServiceGross`
- `sellerKUCharges = commissionBaseAmount + GSTOnCommission + sellerPlatformFeeBase + GSTOnSellerPlatformFee + otherApprovedSellerCharges - sellerCredits`
- `KUCommissionRevenue = commissionBaseAmount` (excluding GST)
- `KUCommissionGSTLiability = GSTOnCommission`
- `sellerOutstanding = invoicedSellerCharges - verifiedPayments - prepaidAllocations - creditNotes` (reconcile account ledger and invoice ledger; avoid subtracting same prepaid allocation twice)
- Product GST is never included in KU revenue.
- Buyer payments remain seller-direct; sellerKUCharges are payable to KU separately unless a later, separately approved settlement integration actually transfers/deducts funds.

The precise delivery/platform accounting identity must be adjusted to the CA-approved supplier/agent arrangement.

## 4. Configuration and legal/accounting gates

### 4.1 Configuration entities

Reuse existing seller commercial terms and V64 platform-fee rules. Add only missing structures after schema audit:
- Buyer-facing platform-fee rule (distinct from seller platform fee), with scope, amount model, tax code, effective date, enablement and audit actor.
- Delivery pricing/supplier classification reference, linked to the existing delivery configuration rather than duplicating it.
- Product tax category / HSN mapping and inclusive/exclusive price flag, if not already present.
- Effective-dated tax rule table for service/product tax code, rate, tax component split, place-of-supply applicability and approval metadata.
- KU legal/tax profile (legal entity name, GSTIN, registered address, state code, invoice series and approved service classifications).
- Seller tax profile completion and verification workflow (existing V66 profile may be extended).
- Commission GST classification linked to KU service tax rule.
- Audit log for tax/fee configuration changes.

All tax rules must be disabled/unapproved by default. Admin UI must not allow arbitrary production tax activation without designated tax-authority/finance approval. Record who approved, when, evidence/reference and effective date.

### 4.2 Pre-implementation business/CA sign-off checklist

Document decisions, not assumptions:
1. Are product catalogue prices inclusive or exclusive of GST? Can sellers use different treatment?
2. Is KU GST-registered, and what is the exact issuing legal entity/GSTIN?
3. What is the supply classification/SAC for commission and platform services?
4. What is the correct GST treatment for buyer platform fee?
5. Who is the supplier/principal for delivery: KU, independent delivery provider, or pass-through collection?
6. Is delivery GST included in the quoted delivery fee or added separately?
7. What is the commission base: discounted product taxable value, pre-discount value, or another contract-defined base?
8. Are seller-side platform fees separately taxable and who issues the invoice?
9. What seller GSTIN/place-of-supply fields are mandatory for the chosen invoice arrangement?
10. Which invoice document is a statutory tax invoice versus a commercial account statement?
11. Are credit/debit notes and e-invoicing/e-way-bill requirements applicable at the expected turnover/transaction profile?
12. How are refunds/cancellations and partial item returns treated for product GST and KU service GST?

**Release gate:** Tax collection and statutory GST invoice issuance remain disabled until these decisions are approved by the CA/legal owner and reflected in configuration. Engineering must not provide legal/tax determinations.

## 5. Backend design and API contracts

### 5.1 Services

Create/reuse these responsibilities (names are proposals; fit the existing package conventions):
- `OrderFinancialCalculationService`: pure, deterministic calculation from trusted server inputs.
- `OrderFinancialSnapshotService`: persist/read immutable snapshot and components.
- `TaxRuleResolver`: resolve approved effective-dated rules and supplier/place-of-supply treatment.
- `SellerChargeAccrualService`: create commission, commission GST and seller platform fee entries idempotently.
- `BuyerChargeRuleService`: buyer platform/delivery fee rule resolution.
- `SellerBillingReconciliationService`: aggregate snapshots, ledgers, invoices, credits and payments.
- Extend `SellerBillingInvoiceService`: preview and generate invoices for selected seller/period, preserving all-seller batch capability if still required.
- Extend notification/outbox service only after verifying worker/provider implementation; invoice email must be idempotent and observable.

Keep calculation services separate from controllers and UI. Do not calculate financial amounts in React.

### 5.2 Buyer APIs

Extend existing checkout/order response contracts to return server-calculated financial totals and line components:
- Product taxable subtotal and product GST breakdown.
- Delivery fee and its tax breakdown.
- Buyer platform fee and its tax breakdown.
- Other disclosed fees and taxes.
- Final buyer payable total.
- Snapshot/version and currency.

Order history/detail/receipt endpoints must return the same persisted snapshot. Do not recompute historical totals from current product/rule configuration.

### 5.3 Seller APIs

Extend `GET /sellers/me/billing` or add a paginated order-charge endpoint to return:
- Billing overview and account position.
- Order-wise normalized financial statement.
- Product value and product GST as informational seller sales figures, not KU payable charges.
- Commission base/rate/amount and GST on commission separately.
- Seller platform fee and tax separately where configured.
- Total payable to KU, invoice reference, payment/credit allocation and outstanding state.
- Prepaid ledger, invoice and reversal references.

Seller identity must continue to be resolved from authenticated session; never accept seller ID from a seller client as authority. Enforce seller ownership in all order/invoice/proof queries. Paginate and filter by date/status; do not rely on only the current first 100 ledger rows for complete financial reporting.

### 5.4 Admin APIs

Add/extend endpoints for:
- Seller directory/search for billing.
- Seller billing summary by seller ID (admin authorization).
- Seller order-wise financial statement with date range, order/payment/billing status.
- Preview invoice for seller and period, including line/tax summary and source ledger references.
- Generate invoice for selected seller/period with idempotency and immutable lines.
- Retain an optional batch generate-all action with explicit confirmation and summary.
- Tax/fee configuration read/write with role/approval gates and audit.
- Payment reconciliation, credit/debit notes and adjustment audit.

Never expose private proof BLOBs through general billing endpoints. Keep current protected proof download path and no-store semantics.

### 5.5 Invoice/email APIs and lifecycle

- Invoice generation must be idempotent by seller + billing period + invoice type/series.
- Preview must not create an invoice or consume ledger sources.
- Invoice issuance must transactionally lock seller billing sources, persist immutable header/lines/tax components and mark sources as invoiced.
- Invoice correction must use credit/debit notes or void/reissue rules; never mutate issued source amounts.
- Invoice PDF must distinguish commercial statement from statutory tax invoice and show supplier/seller identities, GSTIN, place of supply, invoice series/number, tax components, taxable values, rates, tax amounts, totals and payment state when applicable.
- Email must contain seller/order-wise statement and invoice attachment or secure authenticated download link. Use an outbox event with unique idempotency key, retry/backoff, attempts, provider message ID and sent/failed timestamps. Do not claim email sent until provider confirms success.
- Verify actual email provider/worker availability and secrets/config before claiming delivery. If unavailable, finish the outbox integration contract but mark delivery pending/not enabled.

## 6. Oracle data model and migration strategy

### 6.1 Proposed logical model

Reuse existing V64–V66 objects where semantically correct. Likely additions/changes after schema inspection:
- `ORDER_FINANCIAL_SNAPSHOTS`: one immutable header per order, unique order ID, calculation version, snapshot hash, currency, item/product totals, buyer charges, seller charge totals and accounting classifications.
- `ORDER_FINANCIAL_COMPONENTS`: immutable line components with component type, owner/payer, supplier, source item/order, taxable basis, rate, tax code, tax component, amount and source rule ID.
- `BUYER_PLATFORM_FEE_RULES`: distinct from `SELLER_PLATFORM_FEE_RULES`.
- `GST_TAX_RULES`: approved effective-dated rules, tax code, rate, component split, applicability and approval audit.
- Product tax metadata / product tax-category mapping if no existing product tax source exists.
- KU tax/legal profile and seller tax-profile verification extensions.
- Seller commission-tax ledger/component references, linked to existing `SELLER_COMMISSION_LEDGER` without duplicating commission principal.
- Invoice tax component lines or extension to `SELLER_BILLING_INVOICE_LINES` with source-type compatibility and tax component detail.
- Email/outbox delivery metadata only if current outbox schema/worker cannot support it.

Avoid creating a second prepaid ledger, commission ledger, platform fee ledger or invoice header system. Prefer extending existing source-linked billing lines and snapshot tables.

### 6.2 Data constraints

- Oracle `NUMBER` precision/scale suitable for INR, explicit `NOT NULL`, foreign keys, check constraints and indexes.
- Unique order snapshot per order; unique component identity/source rule to prevent duplicate accrual.
- Unique source-to-invoice line identity; unique seller/period/invoice type.
- Append-only financial components; corrections by reversals/credit/debit notes.
- Store rule IDs, rates and calculation inputs at time of order.
- Store audit actor/time for admin changes and tax approval.
- Ensure invoice source locking and transaction boundaries prevent double invoicing.
- Reconcile cached balances to append-only ledger and allocation rows.

### 6.3 Migration procedure

1. Fetch current `main`, inspect all Flyway scripts and verify version continuity.
2. Connect to an isolated Oracle schema matching the supported Oracle version and character/LOB settings.
3. Compare `flyway_schema_history` and actual schema objects to repository migration assumptions.
4. Draft the next unused migration version; never assume V67 is free until full migration inventory is checked.
5. Test fresh install and upgrade-from-current-schema paths.
6. Test rollback/recovery strategy (Flyway migrations may be forward-only; provide compensating migration where needed).
7. Validate BLOB/CLOB, indexes, constraints, unique conflicts, locking and query plans.
8. Run backend integration tests against Oracle, including concurrent duplicate order/invoice/top-up attempts.
9. Only after explicit approval, deploy migration to staging; verify Flyway success and application health.
10. Do not enable production tax rules or real charges until CA sign-off and staging reconciliation pass.

## 7. Buyer UX requirements

Checkout and order detail must show a transparent breakdown:
- Items subtotal / product taxable value.
- Discounts and coupon allocation.
- Product GST (by applicable rate/component).
- Delivery fee.
- Buyer platform fee.
- GST on delivery/platform services, separately.
- Final amount payable.

Additional rules:
- Clearly label product GST versus KU service GST.
- Show “Delivery fee” only for delivery; pickup follows the configured zero-fee rule.
- Multi-seller checkout must reconcile the buyer group total to seller suborders and allocated delivery amounts without duplicate fees/tax.
- Server response is authoritative; UI renders server totals.
- Before final order placement, show the exact amount to be paid; after placement, order detail uses the saved snapshot.
- No hidden fee; no fee is added after confirmation without an explicit order change/consent flow.
- Keep checkout mobile-first and accessible; test 360px, 390px, 430px widths.

## 8. Seller UX requirements

### 8.1 Billing overview

Display:
- Product sales value (gross and tax split) as sales information.
- KU commission before GST.
- GST on KU commission.
- Seller-side platform fee and its GST if configured.
- Other KU charges/credits.
- Total payable to KU.
- Paid to KU, prepaid credit applied, outstanding amount.
- Invoice count/status and pending top-ups.

Never present product GST as KU revenue or a seller fee.

### 8.2 Per-order charges view

Each order's “View financial breakdown” must show:
- Product lines, taxable value, product GST and product gross.
- Buyer delivery/platform charges and applicable service GST as buyer charges, not seller deductions.
- Commission base, rate, commission amount and commission GST separately.
- Seller platform fee and applicable tax separately.
- Total seller payable to KU, invoice status, verified payment/prepaid allocations and remaining outstanding.
- Refund/reversal/credit note references.

Use explicit status labels: Not invoiced, Invoiced, Partially paid, Paid to KU, Reversed/Credited, Disputed. Keep buyer payment and seller billing separate.

### 8.3 Seller email and statement

On invoice issuance send:
- Invoice number/date and period.
- Order-wise product/commission/platform charge summary.
- Commission GST and any other service tax as separate columns.
- Credits/reversals and payments/prepaid allocations.
- Total payable to KU and outstanding balance.
- PDF attachment or secure link; do not expose public unauthenticated invoice URLs.

## 9. Admin UX requirements

Create a dedicated **Seller Financial Reconciliation** view:
1. Search/select seller by store name, seller ID and permitted identifying fields.
2. Select date range and filters (order status, payment status, invoice status).
3. Summary cards: product sales, product GST, commission base, commission revenue, commission GST, seller platform fee, buyer delivery/platform totals, seller amount payable, collected/allocated and outstanding.
4. Order-wise table with columns for order/date/status, product taxable value, product GST, delivery, buyer platform fee, service GST, commission base/rate/amount, commission GST, seller platform fee/tax, KU payable, invoice and settlement status.
5. Expand a row to inspect component/tax rule IDs, ledger references, snapshot hash and adjustments.
6. Preview a seller's monthly invoice before issuance.
7. Generate invoice for the selected seller and period; retain a separately permissioned batch action if operationally needed.
8. Download CSV/PDF reconciliation report.
9. Show explicit reconciliation errors where order snapshot, ledger, invoice and payment allocations do not agree.

Admin controls:
- Configure commission terms and seller platform fee separately from buyer platform fee.
- Configure buyer platform fee and delivery tax classification only after business/legal approval.
- Configure tax rules with effective dates and approval audit.
- Never edit an already-issued order snapshot; use adjustment/reversal flow.
- Permission-separate rule authoring and tax approval if possible.

## 10. Revenue, tax and reconciliation reports

Build reporting from immutable snapshots + ledgers, not from live product prices:
- GMV / product sales value.
- Product GST (seller tax, excluded from KU revenue).
- KU commission revenue excluding GST.
- GST on commission.
- Seller-side platform-fee revenue excluding GST and related tax.
- Buyer platform-service revenue and GST only where KU is legally supplier.
- Delivery fee collected, provider payable/pass-through and recognised revenue according to the signed delivery model.
- Invoice billed, cash received, prepaid allocations and seller outstanding.
- Refunds, commission reversals, credit/debit notes and tax adjustments.

Reports must label GMV, invoiced charges, recognised revenue, GST liability and cash collection separately. Do not equate billed amount with revenue or revenue with cash received.

## 11. Refund, cancellation and correction handling

- Define accrual eligibility consistently with existing paid/delivered order lifecycle.
- Partial item refund: allocate refund to item/tax components and reverse product GST/commission proportionally as legally required.
- Full cancellation before accrual: no commission/platform fee unless an approved contractual cancellation fee exists.
- Refund after commission accrual: append proportional commission reversal and corresponding commission GST reversal/credit-note component.
- Reverse seller platform fee only under configured contractual rule.
- Reverse/adjust buyer platform and delivery fee based on actual refund policy and service fulfilment.
- Prepaid allocations already consumed must be restored or credited through a linked ledger entry when the underlying invoice/charge is credited.
- Never delete or mutate issued invoice rows; issue credit/debit note or void/reissue according to CA-approved process.
- Make each refund/reversal idempotent by return/refund source ID.

## 12. Security, privacy, reliability and performance

- Seller APIs resolve seller identity from authenticated principal; enforce seller ownership for order, invoice, statement and proof.
- Admin endpoints require appropriate admin role; tax approval and fee configuration mutations require actor, reason and audit.
- Never trust client totals, rates, seller IDs or tax flags.
- Private payment proof documents remain protected, no-store, content-type/size validated.
- Invoice download must verify seller ownership or admin permission.
- No public invoice/proof object storage links unless explicitly signed and short-lived.
- Add request idempotency and unique database constraints for order snapshot, commission accrual, tax accrual, invoice generation, allocations and email outbox events.
- Lock seller billing account and invoice source rows in deterministic order to avoid double allocation/deadlocks.
- Use pagination and bounded date filters; do not load all historical rows into the seller/admin browser.
- Index seller/date/order/invoice/status and component-source queries.
- Log correlation IDs and business references, but do not log GST-sensitive identity data, payment proofs, full bank details or document bytes.

## 13. Test plan and acceptance gates

### 13.1 Unit tests
- Inclusive/exclusive product price and multiple product GST rates.
- Discounts allocated across item lines and tax categories.
- Intra-state/inter-state component split using approved resolver fixtures.
- Commission base excludes product GST and uses correct discount basis.
- Commission GST separate from commission revenue.
- Buyer platform/delivery service GST calculation.
- Seller platform fee distinct from buyer platform fee.
- Pickup/free delivery and multi-seller delivery allocation.
- BigDecimal rounding and last-line paise allocation.
- Missing/unapproved tax rule fails closed.
- Rule effective date boundary and historical snapshot immutability.

### 13.2 Backend integration tests
- Order creation saves snapshot in same transaction.
- Checkout idempotency returns same order and same financial snapshot.
- Concurrent order event cannot double accrue commission/platform/tax.
- Seller API cannot read another seller's order/statement/invoice.
- Admin can filter a selected seller and date period.
- Invoice preview does not mutate source ledgers.
- Seller-specific invoice generation is idempotent.
- Invoice lines/tax components reconcile exactly to snapshot/ledger.
- Top-up allocation and payment reconciliation remain correct after GST lines are added.
- Partial/full refunds reverse tax and commission correctly.
- Email outbox is idempotent, retries failures and records provider result.
- Oracle migration fresh install/upgrade/concurrency tests.

### 13.3 Frontend/E2E tests
- Buyer checkout shows every required component and exact backend total.
- Buyer order history retains original tax snapshot after rules change.
- Seller order detail displays commission and GST separately.
- Seller billing overview reconciles to order detail and invoice.
- Admin selects seller and sees all requested columns and filters.
- Admin invoice preview and issue selected-seller invoice.
- Seller email content/PDF includes order-wise details.
- Mobile viewport coverage at 360/390/430 px.
- Accessibility labels, loading/error/empty states and currency formatting.

### 13.4 Release acceptance criteria
- One persisted financial snapshot per order; no duplicate financial components on retry.
- Buyer total equals server-side item gross plus buyer service gross.
- Product GST is never included in KU revenue.
- KU commission revenue excludes GST on commission.
- Seller commission and commission GST are shown separately.
- Buyer platform/delivery fees and seller platform fee are distinct.
- Seller can inspect every order charge and invoice state.
- Admin can select a seller, reconcile every order and generate that seller's invoice.
- Invoice PDF and seller email contain the correct order-wise charge/tax statement.
- Seller-direct payment semantics remain unchanged.
- All order, ledger, invoice, tax and payment totals reconcile to the paise.
- CA/legal sign-off is recorded before tax rules or statutory invoices are enabled.
- Isolated Oracle validation, security tests, CI and staging smoke checks pass.
- No unvalidated migration or production tax/fee activation.

## 14. Four-PR implementation sequence

The current approved master brief overrides the historical one-consolidated-PR wording. Deliver the workstream in at most four independently mergeable PRs, with one full gate run and documentation update per PR:

| PR | Groups | Theme | Exit gate |
|---|---|---|---|
| PR1 | G0 + G1 + G2 + G3 | Foundation: baseline audit, financial contract, schema, server calculation and immutable snapshot persisted with order creation | G0 accepted; G1 contract approved; isolated Oracle migration validation; calculation/invariant tests; flags OFF |
| PR2 | G4 + G5 | Buyer and Seller experience: quote/order/receipt DTOs, buyer breakdown, normalized seller billing API and seller statements | Buyer totals match server quote/snapshot; seller statement/IDOR tests pass |
| PR3 | G6 + G7 | Admin seller reconciliation, invoice preview/generation, tax-aware invoice document contract/PDF, email outbox and delivery verification | Seller-specific idempotent generation and reconciliation; statutory invoices remain disabled without CA approval; email only marked sent after provider confirmation |
| PR4 | G8 + G9 | Reports, refund/cancellation reversals, final verification and handoff | Revenue/cash/tax reports reconcile; reversals and prepaid restoration are idempotent; full acceptance and deployment checklist completed |

### PR4 implementation checkpoint — G8/G9

The PR4 implementation reuses existing ledgers and invoice/prepaid tables and adds one additive forward migration, V68, to preserve product-only commission refund basis for admin-initiated refunds. V68 is not applied to staging by this PR.

**G8 — reporting**
- Read-only admin report uses immutable V67 snapshots/components, commission ledger, seller charges, invoice/credit-note records, verified top-up ledger, allocation records and refund/adjustment records.
- Reports product GMV separately from KU revenue. KU revenue shown is net commission ledger plus seller platform charges; buyer platform fee and delivery remain separate and unrecognized until supplier/tax classification is approved.
- Invoice billed, paid, credit notes and outstanding-after-credits are separate. Verified seller top-up receipts, prepaid allocations and prepaid restorations are separate; buyer-to-seller direct payments are excluded from KU cash receipts.
- Tax component amounts are reported only when component status is CONFIGURED. Unassessed tax is not presented as zero-rated/exempt. Legacy orders without a snapshot are counted separately and excluded from snapshot-backed GMV.

**G9 — reversals and prepaid restoration**
- Seller return refunds append proportional commission reversals against the exact net `BASIS_AMOUNT` persisted on the original commission ledger entry (which already reflects the basis actually used at accrual, including any unavailable-item refunds completed before delivery). Cumulative reversal is capped at original commission and the return source reference is idempotent.
- Seller-reported completion of unavailable-item refunds also appends a linked commission reversal. Only removed product value is used; delivery-fee refund is not treated as commission-bearing product value.
- Admin credit-note issuance requires an idempotency key. Credit-note IDs are deterministic for invoice/admin/key, and replays return the prior note without a second restoration.
- Admin order refunds require an explicit product-only commission basis, excluding GST and delivery; it is bounded by the order's remaining captured commission basis. V68 leaves historical basis NULL/unknown; further product refunds are blocked until that history is reconciled. Admin and seller refund paths lock the order and reject overlapping refund workflows.
- Admin financial reporting includes processed/pending admin refund amounts, the known product commission basis, and processed historical admin refunds whose basis is unknown. Provider references are admin-recorded external evidence, not independently verified by KU or KU cash outflow.
- Only prepaid allocations already linked to the credited invoice are restored, in reverse allocation order, through append-only `SELLER_PREPAID_LEDGER` CREDIT entries with `CREDIT_NOTE:{creditNoteId}:{allocationId}` references. Original allocation/invoice rows remain unchanged.
- Invoice paid amount is reduced only by restored prepaid. Issued credit notes are separately deducted from net outstanding and from future prepaid allocation capacity. Seller invoice detail, PDF, seller billing summary and admin report show net outstanding after credit notes.
- Seller-reported external refunds are not independently verified by KU. For unavailable-item refunds before commission accrual, the first commission accrual subtracts the removed product value; after accrual, a linked proportional reversal is appended. Admin-initiated refunds persist a separate product-only commission basis in V68; processing appends a reversal when commission exists, or the next first accrual subtracts the stored basis when processing precedes accrual. Percentage seller platform-fee basis is reduced only before charge accrual. The existing V64 schema permits only non-negative `PLATFORM_FEE` rows, so post-accrual seller platform-fee reversal is not automated; an approved policy and append-only representation are still required. Admin invoice credit notes remain the correction route for already-billed seller charges.
- Buyer payments remain seller-direct. No tax activation, statutory tax invoice, buyer-fee activation, delivery classification or staging migration is included. V68 is additive and awaits post-merge staging application.

**PR4 acceptance still required:** exact-head backend tests, frontend checks/build, browser E2E/read-only smoke, CodeQL, dependency scan, ZAP, Docker security, source/complexity audit and post-merge Render live-deployment verification.

Dependencies flow forward only. A PR must remain independently deployable with all new flags OFF. No later PR may leave an earlier PR half-wired. All schema design for the workstream is coordinated in PR1; a later migration requires a newly discovered, documented justification. No staging migration occurs without explicit owner approval after isolated Oracle validation.

Recommended conventional commit boundaries remain small and reviewable:
1. `docs: define audited order financial and GST contract`
2. `backend: add immutable order financial snapshot and rule model`
3. `backend: calculate order taxes and KU charges server-side`
4. `backend: expose seller/admin financial reconciliation APIs`
5. `frontend: show buyer and seller financial breakdowns`
6. `admin: add seller-wise order reconciliation and invoice preview`
7. `billing: add tax-aware invoices and verified email delivery`
8. `tests: cover tax, ledger, invoice, refund and access invariants`

## 15. Explicit out-of-scope items for this PR

- Automatic deduction of KU charges from buyer payment or seller bank account.
- Payment aggregator/escrow implementation.
- Automatic GST return filing or tax payment.
- Tax/legal advice or choosing rates without CA approval.
- Rewriting historical order amounts or silently migrating old orders to current rates.
- Enabling new seller fees by default.
- Suspending sellers automatically based on outstanding balance.
- Treating delivery pass-through as KU revenue without an approved contract/accounting model.

## 16. Implementation handoff checklist

Before coding:
- [ ] Re-fetch main and verify baseline SHA is still current.
- [ ] Inspect complete Flyway version list and actual Oracle `flyway_schema_history`.
- [ ] Inspect product entity/schema for HSN/tax-inclusive price metadata.
- [ ] Inspect checkout DTOs, order response DTOs, buyer order history/receipt and all order write paths.
- [ ] Inspect commission eligibility triggers and every refund/cancel path.
- [ ] Inspect delivery pricing, provider contract and accounting ownership.
- [ ] Inspect mail provider, notification worker/scheduler and deployment secrets.
- [ ] Confirm CA/business decisions in §4.2.

Before merge:
- [ ] All acceptance criteria in §13.4 pass.
- [ ] No duplicate fee or tax source/ledger.
- [ ] Isolated Oracle migration tests pass.
- [ ] CI, security scans, backend tests, frontend tests and E2E pass.
- [ ] Document known limitations and CA approval status in PR.
- [ ] Do not run staging migration until user explicitly approves after isolated validation.

---

## Historical implementation plan and progress notes (preserved)

The material below is retained from the prior version for traceability. If any statement conflicts with the authoritative requirements above, the authoritative sections 1–16 take precedence.

# Seller Revenue, Billing & Prepaid Balance — Implementation Plan

**Scope:** Seller-side commercial billing only. This document is the implementation authority for the seller revenue/billing workstream.

## 1. Goals

Build a mobile-first seller billing experience and admin-configurable billing system that makes every amount payable to KuraliUpdates transparent.

The seller must be able to answer, at any time:
- What did KuraliUpdates charge me for each customer order?
- What is the platform fee for that order?
- What is the commission for that order?
- What other charges (subscription, AI usage, campaign adjustments, taxes/credits) were applied?
- How much have I paid in advance (prepaid credit)?
- How much has been consumed from prepaid credit?
- How much do I currently owe KuraliUpdates?
- Which invoices/payments are pending, verified, overdue or disputed?

Preserve seller-direct customer payments. KuraliUpdates does not collect buyer funds, deduct seller fees from buyer payments, or auto-debit the seller's bank account.

## 2. Existing repository foundation

The repository already contains:
- Effective-dated `SELLER_COMMERCIAL_TERMS` with COMMISSION, SUBSCRIPTION and HYBRID pricing models.
- Admin endpoint `PUT /api/v1/admin/sellers/{sellerId}/commercial-terms`.
- Seller endpoints for current commercial terms, subscription invoices and commission ledger.
- `SELLER_COMMISSION_LEDGER` commission accrual and return-reversal logic.
- `SELLER_SUBSCRIPTION_INVOICES` monthly subscription billing and admin recording of externally received payment references.

Extend and integrate these capabilities. Do not create a parallel commission ledger or duplicate subscription invoices. Existing customer payments and seller refunds remain seller-direct.

## 3. Per-order seller charge transparency (new explicit requirement)

Add a per-order financial breakdown to seller order detail and seller billing ledger. For each order, show separate, named line items where applicable:
1. **Platform fee** — the configured seller-side platform fee associated with that customer order.
2. **Commission** — commission calculated from the configured commission basis and effective rate.
3. **Other order charges/credits** — only when configured and supported by the ledger.
4. **Tax** — separately shown only where tax treatment has been reviewed/configured.
5. **Order total payable to KuraliUpdates** — sum of applicable seller-side charges less credits.

Do not conflate a buyer-facing fee with a seller payable. Inspect the existing order DTOs, checkout calculations, seller commercial terms and ledger before implementation. Identify whether the existing “customer order platform fee” is buyer-paid, seller-paid or merely displayed. Preserve its current accounting semantics; do not charge the same fee twice. If a seller-side platform fee is not currently persisted as an attributable order charge, add an explicit admin-configurable charge rule and immutable per-order snapshot before displaying or accruing it. Do not infer fee amounts from the order total.

Seller order UI:
- Show a “KuraliUpdates charges” section inside each order detail.
- Show platform fee and commission as separate rows, with rates/bases where relevant.
- Show total order charges and the status (unbilled, included in invoice, paid from prepaid balance, partially covered, outstanding, reversed/credited).
- Link each row to its ledger entry and invoice.
- Keep buyer payment amount and seller proceeds visually separate from platform charges.

## 4. Seller prepaid balance / account credit

Implement a seller prepaid account ledger. This is a credit balance funded by payments the seller makes in advance; it is not buyer money, escrow, or an automatic bank debit.

Required seller summary:
- Total prepaid amount ever received.
- Available prepaid balance now.
- Amount consumed against charges.
- Pending top-ups/payment submissions.
- Total outstanding amount owed to KuraliUpdates.
- Net account position, clearly labelled (credit available versus payable).

Admin controls:
- Configure allowed top-up methods and instructions (UPI/bank transfer initially).
- View seller top-up submissions and uploaded proof.
- Verify, reject or request more information.
- Add an auditable manual credit/debit adjustment with mandatory reason and admin actor.
- View the complete prepaid ledger and reconciliation.

Seller controls:
- View UPI/bank transfer instructions.
- Submit top-up amount, transaction/UTR reference and optional proof.
- View pending/verified/rejected status.
- View prepaid balance and all movements.

Balance application policy:
- Admin-configurable whether verified prepaid credit automatically offsets eligible seller charges or requires manual application.
- Never use unverified top-ups.
- Never allow a negative available prepaid balance.
- Apply credits deterministically to eligible charges/invoices, oldest due first by default, with ledger references.
- Support partial coverage: e.g. ₹500 prepaid against ₹800 due leaves ₹300 outstanding.
- Refund/charge reversal after prepaid application must restore the corresponding seller credit or reduce outstanding according to the original settlement path.
- Prevent duplicate top-up credits by unique transaction reference/idempotency key.
- A payment received directly by a seller from a buyer must never be counted as prepaid funds to KuraliUpdates.

## 5. Admin-configurable pricing and offers

Admin can configure effective-dated seller-specific or plan-default terms:
- Commission model/rate and commission basis.
- Platform fee model/rate/fixed amount and charge basis, if applicable.
- Subscription amount and billing frequency.
- AI service prices and billable event definitions.
- Tax settings after CA review.
- Effective dates, enable/disable state and seller overrides.

Offer campaigns:
- Fixed or percentage discount.
- Explicit 100% discount / ₹0 offer.
- Original price displayed with strikethrough and offer price displayed as ₹0.
- Start/end date, duration/billing cycles, eligibility, seller cap, first-time-only option, auto-apply/coupon mode.
- Pause/resume/terminate and redemption audit.
- Snapshot offer and discount on each invoice/charge. Changes to a campaign must not rewrite issued invoices.
- A 100% discount creates a traceable zero-value charge/credit and no payable amount for that discounted component.

## 6. Consolidated seller billing

Consolidate eligible charges into monthly invoices, while retaining real-time per-order charge visibility:
- Per-order platform fee and commission ledger entries.
- Subscription charges.
- Billable AI usage.
- Other admin-enabled seller charges.
- Campaign discounts and credits.
- Applicable taxes and credit notes.

Invoice generation must be idempotent. Issued invoices are immutable; corrections use credit/debit notes or adjustment entries. Each invoice contains seller billing identity, invoice number/date, period, line item descriptions, rates/bases, original prices, discounts, tax breakup, total, credits applied, prepaid amount applied, remaining due and due date.

Seller can view/download PDF invoices and receipts. Notify in-app when invoice is issued, payment is due, top-up is verified/rejected and payment is reconciled. Email may supplement in-app notifications.

## 7. Payment workflow

Initial release uses externally completed UPI/bank transfers:
1. Seller sees payable balance and payment instructions.
2. Seller transfers funds and submits UTR/reference and optional proof.
3. Admin verifies payment.
4. Verified payment becomes prepaid credit or settles a specified invoice according to seller/admin selection.
5. Ledger and invoice statuses update transactionally.
6. Seller receives confirmation and a downloadable receipt.

No payment gateway, escrow, buyer-payment deduction or automatic bank debit is introduced in this phase.

## 8. Mobile-first UI

Seller portal sections:
- Billing overview: outstanding amount, available prepaid credit, total prepaid received, charges this month, recent invoices.
- Per-order charge breakdown: platform fee, commission, bases/rates, total and settlement status.
- Transactions: charge, payment, top-up, prepaid application, reversal and adjustment history.
- Invoices: amount, due date, paid/part-paid/overdue/zero-value status, PDF download.
- Add prepaid balance: payment instructions and transaction proof submission.
- Plans & offers: active plan, price, campaign, strikethrough regular price, discounted price and expiry.

Use responsive card layouts, large touch targets, readable amounts, clear status labels, no dense horizontally scrolling financial tables, and test 360px, 390px and 430px widths.

Admin portal:
- Seller revenue dashboard.
- Pricing plans and seller-specific terms.
- Platform fee/commission configuration.
- Offer campaigns.
- Invoice list and PDF preview.
- Prepaid top-up verification and account ledger.
- Payment reconciliation and audit history.

## 9. Data model direction

Reuse `SELLER_COMMERCIAL_TERMS`, `SELLER_COMMISSION_LEDGER` and `SELLER_SUBSCRIPTION_INVOICES` where appropriate. Introduce new Flyway migrations only after auditing current schema and all existing order/charge/payment paths.

Likely new tables (final names/columns determined during code audit):
- Pricing plan headers/items if reusable plans are needed.
- Offer campaign and redemption records.
- Platform-fee rule/effective-dated configuration if no existing source of truth exists.
- Per-order charge snapshots/ledger entries for platform fee and other charges.
- Seller prepaid account ledger (append-only).
- Seller top-up/payment submissions and private proof metadata.
- Consolidated billing invoice headers/items.
- Invoice settlement/allocation records linking prepaid credits and payments to charges/invoices.
- Billing audit records.

Use decimal monetary types, immutable references, unique idempotency constraints, seller ownership checks and transactional ledger updates. Do not store a mutable balance as the only source of truth; derive/reconcile it from append-only entries or maintain a transactionally updated cached balance with reconciliation.

## 10. Backend/API work

Admin endpoint families:
- Pricing plans and seller commercial terms.
- Platform fee rules and commission settings.
- Offer campaign CRUD and seller eligibility.
- Seller invoice generation/list/detail/PDF.
- Prepaid top-up verification/rejection.
- Manual adjustment with reason and audit.
- Seller account ledger and reconciliation.
- Payment instruction configuration.

Seller endpoint families:
- Billing overview and account position.
- Per-order charges and charge history.
- Invoices and PDF download.
- Prepaid balance and ledger.
- Top-up submission and status.
- Current pricing plan and campaign offers.
- Payment receipts.

All seller IDs must be resolved from authenticated identity. All admin mutations require admin authorization and audit metadata. Never trust client-supplied charge amounts or balances.

## 11. Accounting and business rules

- Keep buyer-facing platform fee separate from seller-side fees.
- Confirm whether an existing platform fee is buyer-paid or seller-paid before changing accounting.
- Commission accrues only under existing eligible order state/payment conditions and uses the effective terms applicable to the order.
- Preserve proportional commission reversals for confirmed refunds.
- Charge entries, prepaid receipts, allocations, reversals and adjustments are immutable and idempotent.
- Seller outstanding = eligible posted charges + taxes - credits/verified payments allocated - prepaid allocations, with invoice-level and account-level reconciliation.
- Available prepaid = verified prepaid receipts + credit restorations - applied allocations - approved withdrawals/refunds.
- Do not count pending payment submissions as funds.
- Do not silently auto-suspend sellers for overdue invoices in this release.
- CA/legal review is required for GST invoicing, platform fee characterization, credit notes, seller contracts and applicable e-invoicing requirements before live billing.

## 12. Implementation groups (one consolidated PR)

1. Audit current order DTOs, checkout fee calculation, seller charge display, ledger, invoices, notifications and admin UI. Produce a field-to-source mapping; identify all existing charges and prevent duplicates.
2. Update this documentation and architecture/API inventory.
3. Add Flyway schema for platform fee snapshots, prepaid ledger/top-ups, invoice consolidation/allocations and campaign data as required.
4. Implement pricing, effective-dated rules and offer campaigns.
5. Implement per-order platform-fee/commission attribution and seller order-detail display.
6. Implement prepaid top-ups, admin verification, ledger and balance application.
7. Implement consolidated invoice engine, PDF and receipts.
8. Implement seller mobile billing screens and admin billing screens.
9. Implement notifications and reminders.
10. Add migration, service, API, security, idempotency, accounting reconciliation, responsive UI and E2E tests.

## 13. Acceptance criteria

- Seller sees each customer order's platform fee and commission separately.
- Seller can see the fee basis/rate, charge total and invoice/settlement state per order.
- Seller dashboard accurately shows prepaid received, available credit, credit consumed, outstanding amount and pending top-ups.
- Verified prepaid credit can be allocated according to admin policy; pending top-ups never reduce debt.
- Admin can configure rates, fee rules, campaigns and prepaid behavior without code changes.
- 100% campaigns visibly show struck-through regular price and ₹0 offer price.
- Consolidated invoices reconcile to all underlying ledger entries and prepaid allocations.
- No duplicate charges, top-ups, invoice issuance or credit application on retries.
- Buyer payment semantics and seller-direct settlement remain unchanged.
- Seller cannot access another seller's billing data or proof documents.
- All billing and admin actions are auditable.
- CI passes; isolated Oracle migration/recovery and staging verification are completed before enabling real seller billing.


## 14. Initial source audit findings (30 November 2026)

The initial source inspection confirms:
- `SellerCommercialLedgerService` currently accrues a commission ledger entry for eligible delivered/paid orders and creates proportional reversal entries for confirmed seller-recorded refunds.
- `SELLER_COMMISSION_LEDGER` is currently the source for the seller's commission/subscription activity display. The current seller purchase-invoice workspace shows plan terms, subscription invoice rows and recent ledger entries; it does not yet present a per-order charge statement or prepaid account.
- The existing `SELLER_SUBSCRIPTION_INVOICES` flow issues monthly subscription invoices and lets Admin record an externally received payment reference. This is not yet a general seller prepaid wallet/top-up workflow.
- The architecture and end-to-end flow documentation describe platform commission/platform fee accounting, but the initial source search did not establish a separate persisted seller-side per-order platform-fee amount or a dedicated platform-fee ledger entry.
- Therefore, do not assume the buyer-facing checkout platform/delivery fee is the seller's platform fee. The implementation audit must inspect checkout calculations, order schema/DTOs, seller agreement and admin fee configuration to map each amount and its payer. Existing commission must not be duplicated under a second platform-fee label.
- Until that mapping is proven, per-order seller statement must expose only amounts supported by persisted ledger/configuration; a new platform fee can be enabled only after an Admin-configured rule and immutable order-level snapshot are added and its payer/accounting semantics are approved.

This source audit is a discovery checkpoint, not proof that every checkout/fee code path has been exhaustively reviewed.

## 12. Implementation progress (2026-11-30)

### Implemented on feature branch
- Added Oracle migration V57 for seller prepaid top-up submissions and an append-only prepaid credit ledger, with unique transaction-reference and top-up idempotency constraints.
- Added seller-scoped billing summary and top-up submission APIs. Pending submissions do not enter the prepaid ledger.
- Added root-admin-only top-up queue and verify/reject API. Verification adds one prepaid credit ledger entry; rejection requires a reason.
- Added a mobile-responsive Seller "Billing & prepaid" workspace showing commission ledger rows with basis/rate, prepaid received/consumed/balance, outstanding platform ledger amount, and top-up history.
- Added an Admin "Seller billing & prepaid verification" screen.
- Added a dedicated regression test file and registered it in CI.
- Preserved the existing seller-direct buyer payment flow. Buyer delivery fees are explicitly excluded from seller payable calculations.

### Not yet complete — do not treat this PR as production-ready
- The repository has no existing persisted seller-side platform fee. V57 does not invent one. Admin-configurable platform fee rules and immutable per-order snapshots still need implementation.
- Per-order commission visibility is currently in the billing ledger; the Seller order-detail card has not yet been integrated.
- Prepaid credit is recorded and reconciled, but invoice allocation/consumption (oldest due first, partial allocation, reversal restoration) is not yet implemented. The displayed consumed amount remains zero until that workflow exists.
- Consolidated monthly invoices across commission, platform fee, subscription and other charge types, invoice PDFs/receipts, invoice corrections/credit notes, and invoice-to-prepaid allocation remain outstanding.
- Campaigns, zero-value promotional invoices, AI usage pricing, tax configuration, UPI/bank instructions management, proof upload, request-more-information status, manual adjustments, and notification/reminder delivery remain outstanding.
- No migration has been run against staging or production, no live charges have been activated, and no deployment has been performed.

The pull request must remain draft until the remaining items are implemented, migrations and services are tested, CI is green, and tax/accounting treatment is reviewed.


## 13. Follow-up implementation update (2026-11-30)

Additional implementation on PR #458:
- V58 adds effective-dated seller-side platform-fee rules and immutable order-level snapshots. No default rule is inserted; fees accrue only when an admin explicitly configures a seller's rule and an eligible paid/delivered order is processed.
- Seller billing summary now reconciles commission/reversal, platform fee, subscription invoice, consolidated invoice outstanding, and remaining prepaid balance. Buyer delivery fee remains excluded.
- Seller Orders workspace now fetches the authenticated billing summary and displays accrued commission/platform-fee entries on active order detail and completed order rows.
- V59 adds consolidated monthly invoices and immutable source-linked invoice lines, plus prepaid allocation records.
- Monthly invoice generation is admin-only and restricted to closed months. It consolidates unbilled commission, commission reversals and platform fees. Unbilled credits are carried forward until offset by a positive invoice.
- Verified prepaid top-ups trigger oldest-due-first allocation, with partial invoice settlement and auditable debit/allocation rows.
- Seller can view monthly invoice status and download a seller-scoped PDF accounting statement. PDF clearly states pre-tax / not a GST invoice.
- Admin can trigger monthly invoice generation from the billing screen.
- The full frontend checks and CI focused backend regressions passed on the tested commit; full backend build and E2E were still running at the latest check. Subsequent PDF changes require the current head's checks to finish.

### Remaining scope / launch blockers
- Tax/GST configuration and calculation require CA-approved tax treatment; current invoices are deliberately pre-tax with zero tax.
- Invoice credit notes, void/correction workflow and immutable adjustment ledger are not yet implemented.
- Top-up proof upload and request-more-information state, and admin-configurable UPI/bank instructions/QR are not yet implemented.
- Seller campaign/offer system, zero-value promotional invoices, AI usage pricing, and billing notifications/reminders are not yet implemented.
- Add Oracle-backed migration and transactional integration tests for top-up concurrency, invoice source uniqueness, partial allocation, reversal carry-forward and seller IDOR.
- Run Oracle migration in staging only after explicit approval; no staging or production migration/deployment has been run.


---

## PR1 implementation progress — 30 November 2026

Approval received for the PR1 audit and proposed schema design. Implementation is underway on
`feature/pr1-order-financial-foundation`, based on main SHA
`78106e012e54c07e3fbdbcbccdbc4a6968f73199`.

### Delivered in this branch so far

- Added Flyway V67 `V67__order_financial_snapshot_foundation.sql`.
- Added product HSN, tax-category and tax-price-mode metadata. The default is
  `UNCONFIGURED`; product HSN/category/price mode are copied into each order-line component.
- Added disabled-by-default GST rule, effective-dated KU tax-profile, buyer platform-fee and
  effective-dated delivery financial-classification structures. No rates or legal
  classifications are seeded.
- Added one immutable financial snapshot per order and append-only component rows with
  product tax metadata, seller/KU tax-profile state, delivery supplier classification,
  unique order/component keys, reconciliation fields and a SHA-256 snapshot hash. Oracle
  triggers reject UPDATE and ordinary DELETE on snapshots/components; deletion is allowed
  only for orders tagged to a validated synthetic E2E run, whose cleanup deletes components
  and snapshots before the order rows.
- Added a deterministic BigDecimal calculator that validates persisted order totals and
  product-line totals before snapshot persistence.
- Added checkout integration: single-seller snapshots are captured in the order transaction;
  multi-seller snapshots are deferred until combined delivery fee allocation and final order
  totals are saved.
- Snapshot captures the effective seller commission term and seller platform-fee rule as of
  order placement. Commission and platform-fee accrual now use those frozen terms for PR1
  orders; pre-PR1 orders retain the existing legacy lookup. The current commission basis is
  recorded as unconfigured for tax-exclusive treatment, so no GST assumption is made.
- Added calculator and persistence tests for component calculation, total reconciliation,
  line/subtotal reconciliation and snapshot row persistence.

### PR1 boundary and known limitations

- Tax status remains `UNCONFIGURED`. Product GST, commission GST, buyer platform-fee GST,
  seller platform-fee GST and delivery GST remain zero/unapplied until approved tax rules and
  legal supplier classifications are configured.
- Existing seller commission and seller platform-fee ledgers remain the source of ledger entries.
  PR1 changes term selection to use the immutable order-time snapshot for new orders; legacy
  orders retain the existing effective-date lookup. Commission basis remains marked
  `UNCONFIGURED` for tax-exclusive treatment pending CA approval.
- Existing seller-direct UPI/COD payment behavior is unchanged.
- The immutable snapshot represents checkout-time buyer-facing financial values. Subsequent
  admin adjustments, returns, cancellations and refunds must be represented by linked
  append-only adjustment/reversal records in the later PR work; never update this snapshot.
- V67 has not been run against staging or production. Actual Oracle
  `flyway_schema_history` and physical schema validation remain required before migration.
- CI and isolated Oracle migration verification are pending PR validation.

### Remaining PR1 work

1. Validate migration syntax and constraints against an isolated Oracle database.
2. Add integration coverage for snapshot persistence and checkout transaction rollback.
3. Verify single-seller, multi-seller and store-pickup snapshot timing.
4. Verify checkout idempotency cannot create a second snapshot.
5. Run backend unit/integration tests, frontend regression tests, security checks and CI.
6. Review the resulting PR diff and update this progress section with exact verification results.

No staging migration, production migration, tax activation, buyer fee activation or invoice issuance
is authorized by this PR1 approval.


---

## PR2 implementation progress — Buyer checkout, order history and seller billing transparency

### Implemented on `feature/pr2-buyer-seller-financial-transparency`

- Added a read-only financial snapshot projection backed by PR1's immutable
  `ORDER_FINANCIAL_SNAPSHOTS` and `ORDER_FINANCIAL_COMPONENTS` tables. Historical values are
  read from the saved order snapshot; this API does not recalculate from current catalogue or
  commercial rules.
- Added buyer-owned `GET /buyers/orders/{orderId}/financial-summary` and seller-owned
  `GET /sellers/me/orders/{orderId}/financial-summary` endpoints. Buyer access is scoped to the
  authenticated buyer user ID and buyer session role. Seller access is scoped to the active
  seller session and the seller profile resolved from the authenticated user.
- Added the shared `OrderFinancialBreakdown` UI to buyer order details/order history and the
  seller order workspace. It shows product value, discounts, product GST, delivery, buyer
  platform fee, buyer service GST and buyer payable. Seller view additionally shows posted
  commission/reversal/platform-fee ledger entries, the captured commission basis/rate state,
  GST on KU commission and KU commission revenue treatment.
- Checkout now explicitly discloses product GST, buyer platform fee and buyer-service GST as
  `Not configured` while the corresponding approved rules remain disabled. No new fee or tax
  is added to the checkout total by this PR.
- Seller UI describes ledger charges as payable to KuraliUpdates separately from customer
  payments to the seller; it does not imply automatic deduction from seller proceeds.
- Legacy orders without a PR1 snapshot display a clear unavailable/legacy message rather than
  reconstructing a historical bill using current rules.
- Added service tests for buyer ownership scoping and persisted snapshot projection.

### PR2 boundaries and remaining validation

- GST rules and buyer platform-fee rules remain disabled; no rates, HSN/SAC legal treatment,
  or tax supplier classification is activated. Product GST, commission GST and service GST
  therefore remain unconfigured, not assumed to be zero-rated or exempt.
- Commission tax-exclusive basis remains pending CA approval. The seller UI does not present
  the unconfigured commission amount as KU net revenue excluding GST.
- Admin seller/date reconciliation, invoice preview/issuance changes, email delivery and
  tax-rule administration remain in the later PR3 scope. Refund/reversal adjustment records
  and final accounting reports remain in PR4.
- Isolated Oracle validation and current-head CI/E2E/security checks are required before this
  PR is considered ready to merge. No staging or production migration/deployment is performed
  by this branch.

## G1 implementation checkpoint — 30 November 2026

The G1 contract is maintained in [Order Financial Contract](ORDER-FINANCIAL-CONTRACT.md). It formalizes component/charge vocabulary, party roles, rounding/allocation, approval lifecycle, disabled feature flags and all twelve §4.2 CA/business decisions. Current source already has V66/V67 financial foundations; G2 must extend those objects rather than create duplicate snapshot, GST-rule, buyer-fee, KU-profile or delivery-classification tables. V67 buyer platform-fee schema supports only FIXED/PERCENTAGE and lacks scope/basis/tier/tax-category fields; tier support requires an explicit forward migration. No rate, legal classification or production default is approved by G1.



---

## Final implementation status — PR1 through PR4 merged (1 December 2026)

This status supersedes earlier sections in this plan that describe PR1–PR4 as in progress. The dated progress notes above are retained as historical implementation checkpoints.

| Workstream | Merged PR | Implemented result | Release caveat |
|---|---:|---|---|
| Immutable order financial foundation | #463 | V67 snapshot/component model, order-time capture, frozen commercial terms, deterministic calculation/reconciliation and immutability guards | V67 application to staging/production and isolated Oracle validation must be verified separately |
| Buyer/seller financial transparency | #467 | Read-only owner-scoped financial-summary APIs and shared snapshot-backed breakdown; legacy orders are not reconstructed | Historical display requires a saved snapshot; unconfigured taxes/fees remain labelled as such |
| Admin reconciliation and statements | #470 | Seller search, paginated order reconciliation, source detail, read-only preview, idempotent seller-period statement issuance, PDF and email status | PDF is a commercial statement, not GST invoice; email outbox remains PENDING without verified worker/provider |
| Reports/refunds/credit notes | #471 | Read-only financial report, proportional commission reversals, unavailable-item refund basis, idempotent credit notes and linked prepaid restoration | V68 not applied; seller platform-fee post-accrual reversal is not automated |

### Post-merge responsive UI follow-up

- Seller order cards and shared financial breakdown are width-constrained and use wrapping label/value rows to avoid horizontal overflow on narrow screens. Source files: `src/components/Seller/SellerOrdersWorkspace.tsx`, `src/components/shared/OrderFinancialBreakdown.tsx`.
- Admin seller-fee form replaces manually typed seller ID with search and selection using the existing admin seller-directory endpoint. The selected seller's store name, owner, email and ID are populated from the selected result. Source: `src/components/Admin/AdminSellerBilling.tsx`.
- Admin prepaid, fee and monthly invoice sections are constrained to the available viewport; controls and actions stack on mobile.
- UI commits were direct-to-main commits `ce56b30`, `77947f3`, `b735a80`, `1b94925`, `0e4a143`; no separate PR was opened for this follow-up. Vercel frontend contexts failed with `build-rate-limit`, so do not mark the changes deployed or build-verified.

### Final accounting and operational constraints

- Grocery payment remains buyer-to-seller direct. Product GST is seller-side supply tax. KU commission and seller platform fees are separate seller-side charges.
- Buyer platform fee and delivery revenue recognition remain unresolved pending supplier/tax classification and CA approval. Tax components marked unconfigured/not assessed must not be reported as zero/exempt.
- No tax rules/rates, statutory GST invoice behavior or buyer platform fee activation is included. Seller statement PDF is not a GST/tax invoice.
- Invoice outbox PENDING is not email delivery. No provider worker/configuration was verified.
- Historical admin refund basis NULL is unknown, not zero. Seller-reported external refunds are not independently verified.
- V67/V68 merge does not prove Oracle migrations were applied. Verify schema history, isolated migration validation, backup/recovery and explicit deployment authorization.

### Remaining acceptance checklist

1. Validate V67 and V68 against isolated Oracle and verify deployed schema history before applying to staging.
2. Resolve Vercel build-rate-limit, run frontend lint/build and exact-head browser regression tests.
3. Test seller search, select, automatic detail population and fee save using an admin staging account.
4. Test mobile widths 320/375/390/430 CSS px and real iOS Safari/Android browser or WebView.
5. Verify Render deployment and Vercel deployment by exact commit SHA; do not infer deployment from main branch commits.
6. Obtain CA/legal decisions before enabling any tax/fee classification or statutory invoice behavior; implement and verify a real email provider worker before reporting statement emails as sent.



---

## Source: `ORDER-LIFECYCLE-E2E-MATRIX.md`

# Order lifecycle E2E coverage matrix

**Status:** coverage contract for guarded staging lifecycle tests. The API-backed lifecycle suite remains opt-in until dedicated synthetic fixtures and the V15 run-tag migration are verified in the single staging environment.  
**Owner goal:** prove one order from buyer checkout through seller processing and delivery completion, then reconcile inventory and every relevant order-history view.  
**Primary workflow:** `.github/workflows/e2e-login.yml`  
**Browser suite:** `e2e/order-daily-help-lifecycle.spec.ts` (guarded staging-only lifecycle tests; requires the V15 run-tag migration and dedicated synthetic fixtures)

## Flow OL-001 — one complete order, end to end

Use a dedicated synthetic buyer, approved synthetic seller, active synthetic delivery agent, and one uniquely named synthetic product. The product must have known initial stock **S**, price **P**, and enough stock for the test quantity **Q**. Prefer COD for the first lifecycle flow so a real payment is never initiated. Keep the test order identifier and product identifier as run-scoped values; never hard-code IDs from a real customer or seller.

1. **Preflight and baseline**
   - Verify the target is exactly the designated staging frontend and API.
   - Verify the transaction database is isolated from any non-test/customer records, and the run's test identities and product are explicitly allowlisted.
   - Read seller inventory and record product ID, seller ID, unit price, initial stock S, and current product/order history counts.
   - Confirm Q is positive and no greater than S. If isolation or baseline cannot be proven, abort before creating any record.
2. **Buyer discovers and checks out**
   - Sign in as the dedicated buyer using the staging OTP capture endpoint.
   - Find the uniquely named test product and verify seller, price P, and available stock S.
   - Add Q to cart; verify line subtotal, discount, delivery fee, and final total against the displayed checkout calculation.
   - Submit a synthetic Kurali delivery address and choose COD. Submit exactly once; retain the returned/displayed order ID.
   - Assert the order appears once in buyer order history / My Account, with the same item, quantity, amount, address, payment method, and initial status. Reload and revisit history to check persistence and no duplicate order.
3. **Seller receives and fulfils**
   - Sign in as the dedicated seller.
   - Assert the order appears once in incoming orders, with matching order ID, buyer, item/amount, and initial status.
   - Accept the order; verify status advances to `ACCEPTED_BY_SELLER` and remains unchanged on refresh.
   - Mark ready for pickup; verify status advances to `READY_FOR_PICKUP`.
   - Check seller inventory after order placement and after fulfilment. Record actual behavior: if stock is reserved/decremented at placement, the available stock must be S-Q exactly once; if the documented domain contract decrements at a later transition, assert that transition instead. In all cases, stock must never go negative or decrement twice. If no authoritative inventory timing contract exists, report it as a product decision/blocker rather than silently assuming one.
4. **Delivery agent claims and completes**
   - Sign in as the dedicated active delivery agent.
   - Assert the ready order appears once in available pickup orders and is not duplicated in active/completed lists.
   - Claim the order; verify it disappears from available jobs and appears once in this agent's active trips with the same order ID.
   - Verify the delivery address, buyer name, pickup seller, route/map, and customer handover OTP controls are present.
   - Use only a run-scoped synthetic delivery OTP delivered through a safe staging-only capture mechanism. Never read a real customer's OTP or log it.
   - Verify an invalid/malformed OTP does not complete the order. Enter the valid test OTP once; assert the API/UI reports success and the order reaches `DELIVERED`.
   - Reload and verify the order is absent from active trips and present exactly once in completed deliveries.
5. **Cross-role reconciliation**
   - Buyer My Account/order history: exactly one matching order, status `DELIVERED`, stable order ID, correct items/quantity/total/payment/address. It remains visible after reload and re-login.
   - Seller order history/completed orders: exactly one matching order and delivered/completed status; it no longer counts as incoming.
   - Delivery history: exactly one completed order assigned to the test agent; no active/available duplicate.
   - Admin order view/diagnostics (if exposed to the admin role): exactly one order with matching buyer, seller, agent, amount, item and terminal status. Admin visibility must be verified against actual UI/API behavior; don't invent a page if none exists.
   - Inventory: product identity is unchanged; stock reflects exactly one deduction of Q according to the approved inventory contract; price and seller ownership remain unchanged.
   - Global order reconciliation: one order ID, one order line for the expected product/quantity, one seller order row, one delivery assignment, no duplicate completion events, and no unrelated records modified.
6. **Evidence and cleanup**
   - Attach screenshot and video for every scenario; retain trace on failure.
   - Save run ID, synthetic identifiers, before/after inventory values, order status snapshots and cross-role assertions as a sanitized test summary.
   - Cleanup deletes only rows tagged to this exact run through `POST /e2e/cleanup/{runId}`. The cleanup preflight aborts before writes if a tagged order references non-synthetic seller/product data, a booking does not point to its run-scoped synthetic service/professional/slot, or an order state makes inventory restoration ambiguous. It restores the quantity reserved by tagged orders, releases only the exact booked synthetic slots, then deletes dependent items/messages before parent rows. Never truncate tables, reset the database, or delete by broad status/date/user queries. If the preflight refuses cleanup, retain the records and report the run ID for manual review.

## Required role-specific order-history assertions

| View | Required assertions |
|---|---|
| Buyer checkout/confirmation | One submission, visible order ID, amount arithmetic correct, no duplicate on reload |
| Buyer My Account / order history | Order persists; item/quantity/total/payment/status agree with source order; delivered status updates |
| Seller incoming orders | Order appears once; status transition is monotonic; no completed order remains incoming |
| Seller inventory | Initial stock, ordered quantity, and final stock reconciled; no negative or double decrement |
| Delivery available jobs | Ready order appears once; only eligible, unassigned order is claimable |
| Delivery active trips | Claimed order assigned to correct agent exactly once; no duplicate card |
| Delivery completed history | Delivered order appears once and is no longer active/available |
| Admin orders/diagnostics | If exposed, order and actor relationships match; no duplicate rows or inconsistent terminal status |
| API/database reconciliation | One canonical order ID; consistent line items, status, seller, buyer, delivery agent, inventory ledger/quantity |

## Additional applicable scenario matrix

Each negative case must assert no unintended mutation. Each retry/idempotency case must verify exactly-once effects.

| ID | Scenario | Expected result |
|---|---|---|
| OL-002 | Buyer submits checkout with missing recipient/address | Validation blocks submit; no order created |
| OL-003 | Buyer tries to order quantity greater than available stock | Clear rejection; no order and no stock change |
| OL-004 | Product has zero stock / is unavailable | Cannot be ordered; no order created |
| OL-005 | Stock changes between product display and checkout | Server revalidates stock; no oversell |
| OL-006 | Double-click checkout / retry after slow response | One canonical order and one inventory effect |
| OL-007 | Price or discount changes between listing and checkout | Server-calculated amount is authoritative; no stale-price overcharge |
| OL-008 | Delivery fee/free-delivery threshold boundary | Correct fee at below, exact, and above threshold |
| OL-009 | Valid/invalid/expired coupon | Correct discount; invalid coupon doesn't change order total |
| OL-010 | COD checkout | Order/payment state follows COD contract; no gateway/payment side effect |
| OL-011 | UPI/card payment pending, failed, success | Order/payment status agrees; failed/pending payment is not falsely marked paid (use payment sandbox only) |
| OL-012 | Seller accepts then marks ready | Only allowed transitions; state persists after reload |
| OL-013 | Seller repeats accept/ready action | Idempotent or safely rejected; no duplicate status/event/order rows |
| OL-014 | Unapproved seller attempts inventory/order actions | Actions remain unavailable/forbidden |
| OL-015 | Delivery agent not active/unregistered attempts claim | Claim blocked; order remains available |
| OL-016 | Two agents race to claim one order | Exactly one assignment wins; loser cannot show the order as assigned to itself |
| OL-017 | Delivery agent enters malformed/wrong OTP | Order remains undelivered; no payout/credit completion |
| OL-018 | Delivery agent uses valid OTP | One transition to delivered and one payout/credit effect |
| OL-019 | Delivery OTP resend and cooldown | Cooldown respected; latest valid OTP semantics are correct; no leaked OTP in logs |
| OL-020 | Delivered order is refreshed/revisited | Remains delivered; never returns to active/available |
| OL-021 | Cancel before seller acceptance | Allowed policy transition; inventory reservation is restored exactly once if reserved |
| OL-022 | Cancellation after seller acceptance / ready / delivery claim | Policy enforced per state; inventory and assignment reconcile |
| OL-023 | Concurrent orders compete for last units | Aggregate accepted quantity never exceeds stock |
| OL-024 | Buyer history refresh/re-login | Same order shown once, latest status displayed |
| OL-025 | Seller incoming/completed history refresh | No duplicates; delivered orders excluded from incoming counts |
| OL-026 | Delivery active/completed lists refresh | No duplicate order across buckets; terminal order in completed only |
| OL-027 | Cross-buyer isolation | Buyer A cannot view Buyer B's order/history/address |
| OL-028 | Cross-seller isolation | Seller A cannot view or mutate Seller B's order/inventory |
| OL-029 | Cross-agent isolation | Agent A cannot complete an order assigned to Agent B |
| OL-030 | Admin order visibility and filtering | Correct authorized scope, counts, statuses and unique order rows |
| OL-031 | API failure during order submission | User gets safe error; retry does not create duplicate order |
| OL-032 | API failure during status transition | UI does not claim success; reload reconciles to server state |
| OL-033 | Out-of-order/duplicate status refresh | UI renders the canonical most advanced valid server state |
| OL-034 | Product removal/stock update while in cart | Checkout revalidates and prevents stale/unavailable product order |
| OL-035 | Item totals, discounts, delivery fee and final payable | UI, API order and seller view agree within currency rounding rules |
| OL-036 | COD delivery completion and payment reconciliation | Delivery status and COD payment status remain distinct and consistent |
| OL-037 | Test rerun after partial failure | Run-scoped data is isolated; prior run's records are not reused accidentally |
| OL-038 | Test cleanup | Only current run's tagged synthetic records can be removed; unrelated records unchanged |

## Preconditions before enabling transactional browser flow in CI

- [ ] Confirm a separate test database/schema or equivalent strong isolation boundary. The existing environment is called staging, but that name alone is not proof of data isolation.
- [ ] Create or provision run-scoped synthetic buyer, approved seller, active delivery agent, and a product with known stock.
- [ ] Provide a test-only way to read the synthetic order's delivery OTP without exposing OTPs to normal users, logs, artifacts, or production.
- [ ] Define the authoritative inventory deduction/reservation point, cancellation restoration behavior, and idempotency contract with backend behavior.
- [ ] Confirm buyer My Account order-history UI and seller/delivery/admin history views actually exist and identify their selectors.
- [ ] Implement safe run-scoped cleanup or an explicit retain-for-inspection policy.
- [ ] Add an explicit CI gate (for example `E2E_ORDER_FLOW_ENABLED=true`) that defaults off and fails closed unless every isolation precondition is present.
- [ ] Run the first full lifecycle manually against synthetic isolated data; inspect screenshots/video/trace and before/after reconciliation before enabling it on schedule.

**Important current limitation:** the existing Playwright suite covers site/login/session checks and read-only smoke probes. It does not yet execute OL-001. Do not describe a green current CI run as proof that ordering, inventory reconciliation, or cross-role order history passed. The next implementation step is the safe fixture/isolation gate and then an executable OL-001 flow.
