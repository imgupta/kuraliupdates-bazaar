# Validation reference — UI and backend

**Source baseline:** PR #518 branch `cleanup/c2-admin-seller-location-review-service` at `930db03ecc674e22cda38bfdf4df3544eeb8ba75` (24 December 2026). Re-check this branch head when consuming the reference; it is not a statement about the deployed staging or production revision.  
**Scope:** browser-side input constraints, frontend domain validators, API request DTO constraints, controller/service business validation, authorization/ownership checks and relevant tests.  
**Authority:** the backend is authoritative. UI validation improves usability and prevents avoidable requests; it is not a security, integrity or authorization boundary.

This is a source-derived validation inventory, not a claim that every request has a typed DTO or that every field is validated identically at every layer. Several endpoints intentionally accept dynamic `Map` payloads and validate them manually. For each code change, re-check the exact component, API client, controller, DTO, service, repository and migration rather than copying a rule from a neighbouring flow.

## 1. Validation layers and interpretation

| Layer | What it enforces | What it does not prove |
|---|---|---|
| HTML controls | `required`, input types, `min`, `max`, `step`, `maxLength`, accepted file picker types | Requests can bypass browser controls; HTML constraints are not server validation |
| Frontend domain/form logic | Normalization, format checks, cross-field checks, selection requirements, duplicate-submit prevention, user-facing errors | Client state and payloads are untrusted |
| API DTO validation | Jakarta Bean Validation constraints where controller uses `@Valid` | DTOs without annotations, unannotated controller payloads or business-state eligibility |
| Controller validation | Role/session checks, required dynamic-map values, enum allowlists, request parsing | Does not replace service transaction checks |
| Service validation | Ownership, status transitions, inventory, pricing, time windows, policy, locking, idempotency, evidence and cross-record constraints | External provider/bank actions are not verified merely by recording a reference |
| Database constraints/transactions | Uniqueness, referential integrity, row locking, conditional updates and atomic persistence where defined | A migration file existing does not prove it is applied to the live Oracle schema |

**Important:** `@Valid` is present on the major typed buyer checkout, seller product/discount, address/profile, Daily Help booking/provider and admin financial-configuration requests. It is not universal. Dynamic-map endpoints such as returns, privacy, seller application drafts, top-ups, invoice line review and negotiation messages depend on explicit controller/service checks. See the endpoint and DTO source before assuming Bean Validation runs.

## 2. Buyer identity, registration and OTP

### Browser validation

- Buyer registration trims the name, lowercases email and strips non-digits from phone before submission.
- Name must be non-empty; email must match the frontend email expression; normalized phone must be exactly 10 digits.
- If the optional address section is expanded, address line, ward, locality, six-digit PIN and a selected map location are required.
- Email/mobile OTP fields require six digits when their respective channels are enabled.
- Registration checks the identity before sending OTP, loads the active channel policy and sends only to enabled channels.
- Buyer resend button uses a 60-second countdown. This is a UI timer, not the server cooldown value.
- Seller sign-in/registration screens similarly require a valid email and six-digit OTP. Seller registration requires both email and mobile contact verification through the lead workflow before submission.

### Backend validation and controls

- `SendOtpRequest.identifier` is `@NotBlank`; `VerifyOtpRequest.email` has `@Email`; `phone` has a ten-digit pattern.
- `AuthService.registrationCheck` validates normalized email format and exactly ten phone digits, rejects an email/phone pair belonging to different accounts, and rejects registering an already-linked role.
- `AuthService.validateRegistration` requires name, email and phone. Delivery and Daily Help professional registration also require a ward number.
- OTP must match six decimal digits, is stored hashed, expires after 10 minutes, is single-use, and becomes unusable after five failed attempts. Failed-attempt and consume updates are persisted independently and use conditional updates.
- Per identifier/type rate limits: at most five OTP sends per hour and 20 verification attempts per hour. A persisted resend guard and recent-OTP check also apply.
- Resend cooldown comes from `DELIVERY_CONFIGURATION.OTP_RESEND_TIMEOUT_SECONDS`, defaults to 20 seconds, and is clamped to 5–300 seconds.
- Registration requires at least one verification channel to be enabled for non-seller roles. Enabled email/mobile channels are both verified when both are required. Seller contact verification is completed through the seller lead workflow, which snapshots its policy at lead creation.
- Sessions enforce expiry/absolute expiry and single-use refresh rotation; role discovery and active-role checks are server-side.

### UI/backend difference

The UI countdown is fixed at 60 seconds while the server setting is configurable from 5 to 300 seconds (20-second fallback). The server wins: the UI may wait longer than necessary or may enable resend before the server cooldown has elapsed. A visible countdown is not a guarantee that the next resend will be accepted.

## 3. Seller registration and onboarding

### Browser wizard checks

The four-step seller wizard calls `validateSellerRegistrationStep`:

| Step | Browser rule |
|---|---|
| 1 — Owner/contact | Non-blank owner/representative name; email format; phone normalized to exactly 10 digits |
| 2 — Shop identity | Non-blank shop name; category selected; registered legal business name required for non-`INDIVIDUAL` constitution |
| 3 — Shop location | Street/locality required; six-digit PIN; map location selected |
| 4 — Documents/consent | GSTIN format checked when supplied and GST certificate required with GSTIN; FSSAI number must be 14 digits and certificate required when supplied; shop-front photo required; agreement acceptance required |

The wizard also requires a verified seller lead/contact pair before completion, six-digit email/mobile OTPs when enabled, and a clean malware-scan result for each uploaded document. Accepted file picker types are PDF/JPEG/PNG for certificates and JPEG/PNG for the shop-front photo.

### Backend rules

- `AuthService.validateRegistration` independently requires name/email/phone, a supported business type (`INDIVIDUAL`, `PROPRIETORSHIP`, `PARTNERSHIP`, `COMPANY`), shop name, category and street/locality.
- Registered legal name is required for non-individual business types.
- Shop PIN must be six digits; latitude/longitude are required and must fall within geographic coordinate ranges; seller location is checked against the configured seller service area.
- Seller agreement acceptance and a non-blank agreement version are required.
- GSTIN format is checked against the 15-character GSTIN pattern when supplied. FSSAI number must be 14 digits when supplied.
- GST/FSSAI requirement is additionally driven by admin compliance configuration and category allowlists; browser optionality does not override a server-required category policy.
- Shared application validation requires owner name, shop name, email and phone; owner/shop maximum 150 characters, email maximum 254 characters and normalized phone exactly ten digits.
- Once a verified lead is linked, email and phone cannot be edited on that application; contact changes require restarting contact verification.
- Submission requires the correct application state, seller agreement, a clean shop-front photo, and clean GST/FSSAI documents whenever the corresponding number was supplied. Seller submission must be linked to a verified lead.
- Admin approval requires clean and admin-verified latest documents: shop-front photo always; GST/FSSAI certificate when the corresponding number is supplied. Application state transitions are allowlisted; ACTION_REQUIRED and REJECTED require a reason.

### Document upload

Backend seller application and seller profile document endpoints enforce:
- allowlisted document type;
- non-empty file, maximum 5 MiB;
- MIME allowlist: PDF, JPEG, PNG;
- file signature must match the declared MIME type;
- sanitized stored filename;
- malware scan/quarantine; when scanning is enabled, an unavailable or indeterminate scanner does not grant a clean state;
- private seller/admin access and admin verification state.

The file picker’s `accept` attribute is only a UI hint. Do not treat it as file validation. The wizard does not provide a reliable browser-side 5 MiB check in the reviewed submit path; the backend limit is authoritative.

## 4. Buyer profile and saved addresses

### Browser checks

- Buyer profile/address forms require the user-facing mandatory fields before save.
- `LocationPicker` rejects non-numeric, non-finite, out-of-range coordinates and the `(0,0)` placeholder; it supports Google Maps or OpenStreetMap fallback.
- Delivery checkout requires a selected saved address and a valid coordinate pair. Store pickup intentionally does not require delivery coordinates.
- Checkout uses coordinates from the selected saved address, not stale profile coordinates.

### Backend checks

- `AddressRequest`: address line is non-blank and at most 300 characters; label at most 50; landmark at most 200; formatted address at most 500; place ID at most 255.
- `ProfileUpdateRequest`: name/locality at most 150; phone, when supplied, must be exactly ten digits; address/formatted address at most 500; address line at most 300; landmark at most 200; place ID at most 255.
- Address records are scoped to the authenticated user. The service ensures a single default address by clearing prior defaults when a new default is selected and automatically defaults the first saved address.
- Address create/update DTO and `BuyerAddressService` do not independently enforce latitude/longitude ranges or reject `(0,0)`. The UI location picker and checkout location helper do. Do not infer that saving an address guarantees a valid map pin; the checkout path must validate it again.

## 5. Seller catalogue, product pricing and discounts

### Product UI

- Product title is required.
- MRP and seller price are number inputs with minimum 0.01 and step 0.01.
- Extra discount is a number input with minimum 0, maximum 100 and step 0.01.
- Stock is a number input with minimum 0 and step 1.
- Submit logic trims title, requires finite positive MRP and seller price, rejects seller price above MRP, rejects discount outside 0–100 and negative stock, then floors stock to an integer.
- Product publishing is disabled unless seller is approved.
- Image URL is optional with browser `type=url`; description/unit/image are otherwise not given an explicit client maximum in this form.

### Backend product contract

- `SellerProductRequest`: title/category `@NotBlank`; MRP/seller price `@NotNull @DecimalMin("0.01")`; additional discount and stock `@PositiveOrZero`.
- `SellerService.validatePrice` independently rejects seller price above MRP and additional discount above 100%. Missing discount defaults to zero.
- Seller session must be active and approved for catalogue mutations; product ownership is checked on update/delete.
- The DTO does not define `@Size` limits for title/category/description/image URL/unit, and `@PositiveOrZero` does not reject null by itself. Do not document a maximum length or mandatory stock value that the code does not enforce.

### Seller bill-discount rules

- UI requires finite minimum bill amount >= 0, finite discount value > 0 and percentage <= 100.
- Backend requires non-null minimum bill amount >= 0, non-blank description, exactly one of percentage or flat discount, and percentage <= 100.
- UI is stricter than the backend for a zero discount value. The backend DTO permits zero for the supplied percentage/flat field unless another service rule rejects it.

## 6. Buyer checkout and order creation

### Browser checks

- Empty carts and duplicate/in-flight submissions are blocked.
- Delivery requires a saved address and valid selected-address coordinates. Store pickup skips that requirement.
- The UI fetches COD/UPI options for every seller in the cart and enables a method only when all sellers support it.
- Buyer sees a review/payment step; browser-calculated subtotal/discount/delivery display is a preview, not the order authority.

### Backend request and business validation

- Single order `PlaceOrderRequest`: buyer name required/max 150; phone exactly 10 digits; optional email must be valid; delivery address required/max 500; locality required/max 150; seller ID required; subtotal/final payable required and non-negative; discount/delivery fee/distance non-negative when supplied; coordinates bounded to latitude ±90 and longitude ±180; place ID max 255; at least one nested valid item.
- Multi-seller `MultiSellerCheckoutRequest`: address required/max 500; locality required/max 150; payment method required; fulfilment mode, when supplied, must be `DELIVERY` or `STORE_PICKUP`; distance non-negative; coordinate bounds; place ID max 255; non-empty nested item list.
- `OrderItemRequest`: non-blank product ID and positive integer quantity.
- Service accepts only COD or seller-direct UPI; store pickup must be enabled by configuration.
- Product rows are locked in deterministic product-ID order. Every product must exist, belong to an approved seller, be eligible under complaint/suspension rules, and have sufficient stock. Closed stores are rejected on the single-seller path. One single-seller order cannot contain multiple seller IDs.
- Multi-seller checkout enforces configured maximum seller count, seller delivery radius, verified seller locations and configured road-route maximum. An unverifiable combined seller route is rejected for a combined checkout.
- Accepted bargain offer must still be accepted, belong to the buyer/product/seller conversation and match the agreed offer price. A client-supplied negotiated price without an accepted offer is rejected; conflicting accepted offers for the same product are rejected.
- Idempotency key format is validated server-side; replay returns the existing order/group only when the prior key/request record is consistent. Client-side double-submit protection is supplemental.
- The backend resolves seller, product price, stock, discount, offer and delivery values from persisted/configured state. Do not treat client-supplied totals as authoritative even though the single-order DTO has subtotal/discount/fee/final-payable fields.

## 7. Daily Help booking and professional operations

### Buyer UI

- Buyer must have a name, phone and service address.
- A service, active availability slot and valid start time must be selected.
- Date picker prevents selecting a date before today in India time.
- UI computes bookable start times in 15-minute increments and restricts duration options to at least the service minimum and no more than 12 hours.
- Booking cancellation is offered only for selected pre-start statuses, with no start/OTP timestamp and a scheduled start still in the future.

### Backend

- `DailyHelpBookingRequest`: service ID, buyer name/phone/address, scheduled start and slot ID required; requested hours constrained to 1–12 by DTO; locality optional.
- Service must exist and be active; requested duration must meet service-specific minimum and convert to 15-minute increments.
- Slot must exist and remain AVAILABLE. Professional must be admin-verified and AVAILABLE; locality must match when both values exist.
- Booking must fit completely inside the selected slot on the same date, be in the future in Asia/Kolkata time, and start on a 15-minute boundary with zero seconds/nanos.
- Existing active bookings are checked with the configured turnaround buffer on both sides. The professional row is locked while conflicts are checked so simultaneous bookings cannot both pass based on stale availability.
- Professional registration is bound to the authenticated account; only that profile owner may update availability/slots, accept jobs or start/complete their bookings.
- Start OTP must be four digits, unexpired and tied to the booking/professional. Completion uses a four-digit OTP or the separately authorized override path; override reason must be 10–1000 characters in the service path.

## 8. Delivery and OTP handover

- Delivery registration DTO requires full name (max 150), phone (max 30), valid email (max 255), vehicle type, vehicle number (max 50), licence number (max 50), current locality (max 150); avatar URL max 500 when supplied.
- Delivery availability must be explicitly supplied as a boolean.
- Delivery OTP verification requires exactly four digits. The assigned, active delivery agent must own the order; seller pickup must have been confirmed; already delivered or wrong-state orders are rejected; OTP must match.
- Combined delivery claim requires the feature/configuration enabled, a valid checkout group with at least two seller orders, within configured seller limit, all orders ready and unassigned, no store-pickup orders, a valid road route and route distance within the configured maximum.
- Rider identity is resolved from the authenticated user. Client-supplied agent ID must match that profile; rider mutations use rider-first locking.
- Return pickup is a separate workflow and uses the reference validation described in section 10.

## 9. Purchase invoice and inventory review

### Browser

- File picker accepts JPEG/PNG/PDF and displays a 5 MiB instruction; no dependable browser-side file-size check was found in the reviewed upload handler.
- Before confirming an extracted line, UI checks that quantity, MRP and selling price strings are present. Manual line creation requires a non-blank name and prevents a second concurrent line action.
- UI refreshes invoice/list state after failures and warns users not to repeat a posting action until current invoice/inventory status is confirmed.

### Backend

- Purchase invoice upload requires an approved seller, non-empty JPEG/PNG/PDF file up to 5 MiB, MIME allowlist and matching file signature. Malware scanning must return CLEAN; unavailable scanner returns service unavailable. Duplicate bill detection returns conflict.
- OCR retry is allowed only while the bill is NEEDS_REVIEW and before product lines exist.
- Manual line: name required/max 255; quantity >0 and <=1,000,000; purchase cost, when supplied, 0–10,000,000; unit, when supplied, non-blank and max 50.
- Review line requires positive quantity, MRP and seller price; seller price cannot exceed MRP; item must still be a pending line owned by the seller/invoice.
- Inventory posting requires at least one confirmed line, zero PENDING lines (each must be CONFIRMED or SKIPPED), product name and quantity/MRP/seller price present; stock quantity must convert exactly to a positive whole number. The UI disables posting until this condition is met, and the backend independently enforces it.
- Upload, OCR retry, manual line, line review, skip, complete-review and inventory-post operations serialize through seller/invoice row locks. The seller must still be APPROVED under the lock before upload or stock posting; inventory posting rechecks invoice state and conditionally links each confirmed line so concurrent/replayed mutations cannot publish the same line twice.
- Manual and reviewed quantities are rejected unless they are positive whole numbers (maximum 1,000,000); fractional quantities are not accepted at review time even though the database stock field is integral.
- OCR output is candidate data, never a trusted product/price/stock record.

## 9A. Seller application continuation, documents and location review

### Seller application

- Self-service create/resume is serialized on the authenticated user row so concurrent first submissions cannot create duplicate applications for one seller account. The owner name may default from the authenticated user; email and phone are taken from that user, not trusted from the request.
- The continuation token is a capability: the server stores only its hash and expiry, and validates it before and again after acquiring the application row lock for applicant edits/submission. Applicant edits are allowed only in DRAFT, IN_PROGRESS or ACTION_REQUIRED; submission is allowed only from DRAFT or IN_PROGRESS.
- Applicant submission requires owner name, shop name, email and a normalized ten-digit phone; owner/shop names are at most 150 characters and email at most 254 characters with a valid email shape. The seller agreement must be personally accepted for the seller-submission path; a verified seller lead must be linked.
- Submission requires a clean shop-front photo, plus a clean GST certificate and/or FSSAI certificate whenever the corresponding registration number is supplied. Admin approval additionally requires the latest required documents to be both CLEAN (or NOT_SCANNED only when scanning is explicitly disabled) and VERIFIED.
- Applicant document uploads are limited to DRAFT, IN_PROGRESS and ACTION_REQUIRED. Supported document types are GST_CERTIFICATE, FSSAI_CERTIFICATE, SHOP_FRONT_PHOTO, SHOP_INTERIOR_PHOTO, TRADE_LICENSE and UDYAM_CERTIFICATE. Files must be non-empty PDF/JPEG/PNG, match their declared file signature and be no larger than 5 MiB. With malware scanning enabled, scanner errors fail closed and the document remains unavailable.
- Admin status values are trimmed and uppercased; supported target states are UNDER_REVIEW, ACTION_REQUIRED, APPROVED and REJECTED. ACTION_REQUIRED and REJECTED require a nonblank reason; every supplied reason is limited to 1,000 characters. The service enforces the transition graph under a row lock and records the authenticated actor/status audit.

### Admin seller-location review

- A null review payload is rejected. `verified` must be an explicit Boolean; truthy strings/numbers are not accepted.
- Coordinates are optional only as a pair: if either is supplied, both must be numeric, finite, latitude must be -90..90 and longitude -180..180. Verification cannot be approved until both stored coordinates exist.
- A supplied reason must be text and is trimmed. Rejection requires a nonblank reason; any reason is limited to 500 characters. The actor is derived from the authenticated admin principal, and the previous/new review status and reason are written to the admin audit trail.

### Buyer refund destination for seller-executed transfers

- The request must be a JSON object and is scoped to the authenticated buyer and an adjustment batch in REFUND_DETAILS_REQUIRED or REFUND_READY.
- `type` is UPI, GPAY or BANK. UPI ID is trimmed/lowercased, at most 128 characters, and must match the UPI handle format. GPay accepts at most 20 raw characters before normalization and must resolve to a ten-digit Indian mobile number beginning 6–9.
- BANK requires a nonblank account-holder name of at most 150 characters, an account number that normalizes to 6–34 digits, and an 11-character IFSC matching the bank format. Overlong/non-text values are rejected; account and IFSC values are never silently truncated.
- Destination details are encrypted before persistence; buyer history exposes only masked destination details. Seller reveal is audited and the transfer is executed outside KuraliUpdates. Seller initiation requires REFUND_READY plus the current destination version so changed buyer details must be re-opened and verified before transfer.

## 10. Returns and proof references

### Buyer return

- UI only offers request when backend eligibility says item is returnable and remaining quantity is positive; quantity select is bounded to remaining quantity; reason must be non-blank.
- Backend parses quantity as an integer and service requires quantity >=1, non-blank reason <=500 characters, delivered order, returnable category, unexpired category window and quantity remaining after unavailable items/previous returns.
- Existing admin refund request/processed or seller refund record blocks a duplicate seller return path.
- Refund path requires confirmed PAID state and supported original payment method UPI/COD. Return/refund must use the original payment mode.
- Return receipt accepted quantity must be between zero and requested quantity; condition is one of GOOD, DAMAGED, PARTIAL, MISSING; note max 500 characters.

### Delivery return proof

- Agent must be approved/available and the return assigned to that agent.
- Collection and seller-handover proof/reference must match `[A-Za-z0-9._:/-]{4,100}`.
- Return state must be PICKUP_ASSIGNED before pickup, PICKED_UP before handover, and HANDED_TO_SELLER before seller receipt. State transitions are server-enforced.

### Known UI/backend difference

The delivery return UI only checks that the proof/reference is non-blank. It does not mirror the backend 4–100 character allowlist regex. The backend rejects invalid references. Buyer return UI also does not enforce the 500-character reason maximum before sending; the service enforces it.

## 11. Financial configuration, top-ups and privacy requests

### Financial configuration DTO/service validation

- Admin financial draft DTOs use typed enums, required effective-from dates, bounded text fields, non-negative/precision-limited monetary/rate values and required reason/evidence fields.
- Tax rate range is 0–100 with four decimal places; tax component splits are validated so component rates are present and within 0–100.
- Buyer fee rule requires fee scope/model/basis/effective date/reason/evidence; fee value is non-negative with three decimal places; optional tier amounts are non-negative with two decimal places.
- Seller/Ku tax profiles have effective dates and bounded GSTIN/legal/address/state/place-of-supply fields; legal/tax identity still requires external verification.
- Effective-to must be strictly after effective-from. Overlapping seller tax-profile effective dates are rejected. Reviewed configurations cannot be edited; a new effective-dated draft is required.
- Admin approval is a separate request with decision, non-blank reason and evidence reference. Approval does not automatically activate a rule.
- UI-specific validation for every financial draft field was not located in the reviewed portal source; the typed backend DTO and service checks remain authoritative.

### Seller prepaid top-up

- Backend amount must be ₹1–₹10,00,000, payment method required, transaction reference must match `[A-Za-z0-9._/-]{6,100}`, duplicate references are rejected.
- Admin decision must be VERIFY or REJECT; only PENDING top-ups can be reviewed; rejection requires a reason.

### Privacy

- Privacy request type is ACCESS, CORRECTION, ERASURE, WITHDRAW_CONSENT or GRIEVANCE; details max 2,000 characters.
- Admin status must be OPEN, IN_REVIEW, COMPLETED or REJECTED. Closing as COMPLETED/REJECTED requires a non-blank resolution note; note max 2,000 characters.
- These validations only create/update a request record; they do not prove the underlying access/correction/erasure action was performed.

## 12. Other dynamic-map endpoints

Some API request records are local to controller classes or use untyped maps rather than dedicated DTOs. Examples include negotiation open/message/offer payloads, seller return request/receipt/refund payloads, privacy requests, seller billing top-ups, seller application details and refund references. Their validation may be in a service method, controller method or not present as a centralized reusable validator.

Do not infer comprehensive length/range validation for these contracts from the frontend. For new or changed fields:
1. add a typed request DTO where practical;
2. add Bean Validation constraints and ensure the controller uses `@Valid`;
3. add cross-field/state checks in the service;
4. enforce ownership and state transition in the same transaction as mutation;
5. add frontend checks for usability, not authority;
6. add tests for valid, invalid, boundary, unauthorized, replay and concurrent requests.

## 13. Verified validation test coverage

Source tree includes focused tests for:
- `tests/sellerRegistrationValidation.test.ts`: seller wizard step requirements, email/phone, legal name, PIN/map pin, GSTIN/FSSAI evidence, shop photo and agreement.
- `tests/sellerProductFormUx.test.ts`: product price/discount/stock UI contract, approval restriction and buyer/seller price-preview parity.
- `tests/checkoutDeliveryLocation.test.ts`: selected-address coordinates, store pickup exception, missing/out-of-range/zero-zero location.
- Backend `OtpServiceTest`, `OtpAttemptServiceTest`, `OtpAttemptServiceJdbcTest`, `ApiRateLimitServiceTest`, `SellerServiceTest`, `OrderServiceTest`, `DailyHelpServiceTest`, `SellerReturnServiceTest`, `SellerReturnServiceRefundGuardTest`, `SellerDocumentControllerTest`, `SellerInvoiceOcrServiceTest`, `AdminFinancialConfigurationServiceTest` and related controller/security tests.

A test file existing in the repository is evidence of test intent/coverage, not proof the latest CI run passed. See [Testing and release](TESTING-AND-RELEASE.md) for execution evidence.

## 14. Gaps and non-parity to keep visible

| Finding | Current source behavior | Documentation/engineering implication |
|---|---|---|
| OTP resend timer | UI uses 60 seconds; backend configurable 5–300 seconds (20 fallback) | UI timer is advisory; server may still return 429 |
| Saved-address coordinates | UI validates coordinate bounds and rejects (0,0); address DTO/service persist optional doubles without the same checks | Checkout must revalidate; consider adding backend address-coordinate constraints if invalid pins must never persist |
| Product numeric fields | UI custom handler checks finite MRP/price, but does not explicitly check finite discount/stock; DTO uses nullable `@PositiveOrZero` for discount/stock | Do not assume every malformed/blank numeric is rejected identically; strengthen UI and DTO/service null/range rules if required |
| Product text fields | DTO requires title/category but has no explicit max lengths for title/category/description/image URL/unit | Do not invent limits; decide and add explicit API limits if product text size must be bounded |
| Return proof reference | UI checks non-blank only; backend requires 4–100 allowed characters | UI should mirror server format to prevent avoidable request failures |
| Return reason | UI checks non-blank; backend additionally caps at 500 characters | Add matching client maximum if desired |
| Purchase invoice file | UI accept list/instruction says 5 MiB; handler does not reliably reject oversized file before request | Backend enforces 5 MiB; add client-side size feedback for UX |
| Invoice line review | UI checks fields are present; backend checks whole-number quantity, numeric positivity, price <= MRP, ownership and pending state | UI now mirrors the whole-number quantity rule; server checks remain authoritative |
| Financial configuration UI | Backend typed DTO/service validations are present; no complete matching client-side validator inventory was found in the reviewed admin portal | Backend is authoritative; do not assume UI mirrors enum/date/precision/cross-field rules |
| Dynamic-map APIs | Validation is distributed and differs by endpoint; seller application, seller-location review and refund-destination paths have explicit source-backed checks documented in section 9A | Continue converting dynamic payloads to typed DTOs selectively; retain service-level state/ownership checks |

This table records observed differences, not authorization to weaken backend rules. The backend checks must remain even after UI parity work.

## 15. Change checklist

When adding or modifying a field, document:
- field name, type, required/optional and normalization;
- client control attributes and custom validation;
- DTO annotations and whether controller uses `@Valid`;
- service cross-field/business checks and allowed states;
- ownership/role checks;
- database constraint/transaction/locking behavior;
- exact error status/message category;
- valid/boundary/invalid/unauthorized/replay/concurrency tests;
- any intentional UI/backend difference and why it exists.


## 16. Source files used for this validation map

### Frontend controls and validators

| Concern | Source files |
|---|---|
| Buyer registration and OTP UI | `src/components/Auth/BuyerRegistrationPage.tsx`, `src/services/domains/authApi.ts` |
| Seller registration rules and wizard | `src/entities/sellerRegistrationValidation.ts`, `src/components/Auth/SellerRegistrationWizard.tsx`, `src/services/domains/sellerOnboardingApi.ts` |
| Map coordinate validation | `src/components/Auth/LocationPicker.tsx`, `src/entities/checkoutDeliveryLocation.ts` |
| Checkout and client-side pricing preview | `src/features/buyer-cart-checkout/ui/CheckoutModal.tsx`, `src/entities/checkoutPricing.ts`, `src/entities/checkoutOrderDraft.ts` |
| Seller product and discount forms | `src/features/seller/SellerPortal.tsx`, `src/components/Seller/SellerProductFormWorkspace.tsx`, `src/features/seller/sellerProductFormPresentation.ts` |
| Daily Help buyer/professional booking | `src/components/Buyer/DailyHelpHome.tsx`, `src/entities/dailyHelpScheduling.ts`, `src/features/daily-help/DailyHelpPortal.tsx` |
| Buyer returns and delivery return proof | `src/features/buyer-orders/ui/BuyerReturnPanel.tsx`, `src/components/Delivery/DeliveryReturnsWorkspace.tsx` |
| Seller purchase bill review | `src/components/Seller/SellerPurchaseInvoiceWorkspace.tsx` |
| Admin MFA and registration OTP controls | `src/features/admin/AdminMfaGate.tsx`, `src/components/Admin/SellerRegistrationOtpConfig.tsx` |

### Backend request contracts, controllers and services

| Concern | Source files |
|---|---|
| OTP/session/registration | `dto/auth/SendOtpRequest.java`, `VerifyOtpRequest.java`, `ProfileUpdateRequest.java`, `AuthController.java`, `AuthService.java`, `OtpService.java`, `OtpAttemptService.java`, `ApiRateLimitService.java` |
| Saved addresses | `dto/address/AddressRequest.java`, `AuthController.java`, `BuyerAddressService.java` |
| Buyer checkout | `dto/order/PlaceOrderRequest.java`, `MultiSellerCheckoutRequest.java`, `OrderItemRequest.java`, `BuyerController.java`, `OrderService.java` |
| Seller catalogue | `dto/seller/SellerProductRequest.java`, `SellerDiscountRequest.java`, `SellerController.java`, `SellerService.java` |
| Seller onboarding/documents | `SellerApplicationController.java`, `SellerApplicationCommandService.java`, `SellerApplicationSubmissionService.java`, `SellerApplicationStatusService.java`, `SellerApplicationReviewService.java`, `SellerOnboardingLeadService.java`, `SellerDocumentController.java`, `ClamAvMalwareScanner.java` |
| Admin seller-location review | `AdminSellerLocationReviewService.java`, `AdminSellerLocationReviewController.java` |
| Buyer refund destination | `SellerOrderAdjustmentService.java`, `RefundDestinationCrypto.java` |
| Purchase invoices | `SellerBusinessController.java`, `SellerInvoiceLineParser.java`, `SellerInvoiceOcrService.java` |
| Daily Help | `dto/dailyhelp/DailyHelpBookingRequest.java`, `DailyHelpSlotRequest.java`, `DailyHelpStartRequest.java`, `DailyHelpCompleteRequest.java`, `DailyHelpController.java`, `DailyHelpService.java` |
| Delivery and returns | `DeliveryController.java`, `DeliveryService.java`, `SellerReturnController.java`, `SellerReturnService.java`, `DeliveryOtpResendGuard.java` |
| Finance/top-ups/privacy | `dto/financial/*DraftRequest.java`, `AdminFinancialConfigurationController.java`, `AdminFinancialConfigurationService.java`, `SellerBillingController.java`, `PrivacyComplianceController.java` |

### Tests reviewed

Frontend: `tests/sellerRegistrationValidation.test.ts`, `tests/sellerProductFormUx.test.ts`, `tests/checkoutDeliveryLocation.test.ts`, plus relevant buyer checkout, Daily Help, return, billing and portal tests.

Backend: `AuthRequestNormalizerTest`, `AuthRegistrationCheckTest`, `OtpServiceTest`, `OtpAttemptServiceTest`, `OtpAttemptServiceJdbcTest`, `ApiRateLimitServiceTest`, `BuyerAddressServiceTest`, `OrderServiceTest`, `SellerServiceTest`, `DailyHelpServiceTest`, `DeliveryServiceTest`, `SellerReturnServiceTest`, `SellerReturnServiceRefundGuardTest`, `SellerDocumentControllerTest`, `SellerInvoiceOcrServiceTest`, `AdminFinancialConfigurationServiceTest` and related controller/security tests.
