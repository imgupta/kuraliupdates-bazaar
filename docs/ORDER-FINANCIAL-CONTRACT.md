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
