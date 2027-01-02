# Backend API reference

**Source baseline:** Current C2 implementation on `cleanup/c2-admin-seller-location-review-service` in PR #518; use the current PR head and its CI checks for exact revision/validation status. The earlier C1 baseline `0102813c7df5a566caa3aeaf27bc03fc94b58f38` is historical, not the sole source authority.  
**Backend:** Spring Boot application in `backend-java-spring`.  
**API base:** `/api/v1` is the configured frontend base prefix; Spring controller mappings below are application-relative paths (the deployment/proxy supplies the prefix where configured).  
**Authority:** controller annotations and method bodies, request/response DTOs, services, security filters and tests. Springdoc generates the runtime OpenAPI document at `/api/v1/v3/api-docs` when `SPRINGDOC_API_DOCS_ENABLED=true`; API documentation is disabled by default on hosted environments and the docs route requires an ADMIN session. `SpringdocOpenApiContractTest` compares generated HTTP method/path pairs with registered production controller mappings, requires a generated 2xx response for each operation, and verifies generated request-body schemas for controller parameters annotated `@RequestBody`. That structural test does not replace field-level DTO/schema, validation-description or prose review in this reference.

## How to read this reference

- Route paths and HTTP verbs below are extracted from controller mapping annotations on the stated source baseline.
- Controller method signatures and DTO declarations determine the exact wire schema. A path listed here is not, by itself, proof of anonymous access or successful runtime behavior.
- Authentication is enforced by `SecurityConfig`, `SessionAuthenticationFilter`, controller checks and service-level ownership checks. Public matcher status does not mean every action in that controller is public.
- For requests/responses that use `Map<String,Object>`, `Map<String,String>`, or JDBC row maps, the implementation currently has a dynamic rather than strongly typed JSON contract. Do not invent fields in clients; inspect the corresponding method body and tests before changing it.
- Date/time, enum, nullability and validation rules must be read from the referenced DTO and service. Unknown contract details are explicitly marked **inspect source before integration**.
- Browser calls use the first-party session/CSRF contract where applicable. Some existing endpoints also explicitly accept a bearer token. Do not assume one auth mode applies to every route.

## Authentication, security and cross-cutting behavior

| Concern | Source-backed behavior |
|---|---|
| Session authentication | `SessionAuthenticationFilter` is inserted before username/password auth; its servlet auto-registration is disabled to prevent running outside the security chain. |
| Public authentication entry points | GET `/auth/csrf`; POST `/auth/send-otp`, `/auth/registration-check`, `/auth/verify-otp`, `/auth/portal-handoff/redeem`. |
| Public discovery | GET `/buyers/products/search`, `/daily-help/services`, `/daily-help/availability`, seller registration OTP settings and seller service area. |
| Public onboarding entry points | POST seller-registration lead capture/contact verification/callback and `/analytics/search`; seller-application continuation uses application-token paths. The retired direct seller registration route `/sellers/register` is no longer exposed. |
| Admin | `/admin/**` requires `ROLE_ADMIN` in the security chain; controller-specific admin checks may apply as well. |
| Staging E2E | `/e2e/**` is permitted through the outer matcher but its controllers independently validate staging/shared run tokens. Never expose these tokens. |
| CSRF/CORS | Browser-cookie contract uses explicit `X-KU-CSRF`; CORS allows the first-party portal origins and local development origins enumerated in `SecurityConfig`. |
| Sensitive responses | Avoid exposing OTPs, session tokens, private document bytes, wallet material, credentials or raw exception/SQL details. |

## Validation reference

The field-level browser/backend rules, request DTO constraints, service-level business checks, upload limits, OTP controls and known UI/backend mismatches are documented in [Validation Reference](VALIDATION-REFERENCE.md). Use it alongside each route's controller and DTO; a route's presence does not imply a universal validation policy.

## Portal route map (web)

The route resolver in `src/app/routing/routeConfig.ts` defines:
- `/` home (or a role dashboard when an independently deployed portal role is configured).
- `/register/buyer`, `/register/seller`, `/register/delivery`, `/register/daily-help`.
- `/account`.
- `/buyer`, `/seller`, `/delivery`, `/daily-help`, `/admin` role dashboards.

The supported role keys are `buyer`, `seller`, `delivery`, `professional`, `admin`. Unknown paths resolve to home in the shared route resolver. See [Portal functional reference](PORTAL-FUNCTIONAL-REFERENCE.md).

## Controller route inventory

Routes below are source mappings, not an authorization guarantee. The base path and HTTP verb are exact annotation-derived paths. The controller source is named in the first column; line numbers are intentionally omitted because they move as code changes.

### Identity and profile

**AuthController**
| Verb | Path | Purpose |
|---|---|---|
| POST | `/auth/send-otp` | Request sign-in/registration OTP |
| POST | `/auth/registration-check` | Check registration state |
| GET | `/auth/csrf` | Obtain browser CSRF token |
| POST | `/auth/verify-otp` | Verify OTP and establish session |
| POST | `/auth/refresh` | Refresh session |
| POST | `/auth/portal-handoff` | Create role/portal handoff |
| POST | `/auth/portal-handoff/redeem` | Redeem one-time handoff |
| GET | `/auth/me/roles` | Current account roles |
| GET | `/auth/onboarding-status` | Current onboarding status |
| GET | `/auth/me` | Current profile |
| PUT | `/auth/me` | Update profile |
| GET | `/auth/me/addresses` | List saved addresses |
| POST | `/auth/me/addresses` | Create address |
| PUT | `/auth/me/addresses/{addressId}` | Update address |
| PUT | `/auth/me/addresses/{addressId}/default` | Set default address |
| POST | `/auth/logout` | End session |

Auth/session contract details: POST `/auth/send-otp` is public but rate-limited and uses persisted OTP resend controls; it accepts a nonblank identifier and LOGIN/REGISTER mode and returns a masked identifier with expiry/cooldown. POST `/auth/registration-check` validates email+10-digit phone and rejects identities belonging to different accounts or an already-owned requested role; a missing request body returns 400. POST `/auth/verify-otp` consumes the OTP and provisions/login-resolves the requested profile server-side. For allowlisted first-party browser Origins, successful verification returns a Secure, HttpOnly, SameSite=Lax session cookie (30-minute idle window) and never echoes the raw token in JSON; non-first-party staging clients retain the explicit bearer compatibility response.

GET `/auth/csrf` bootstraps the Spring Security CSRF cookie; browser mutations require an allowlisted Origin and matching double-submit token. POST `/auth/refresh` atomically rotates the session token, resets the 30-minute idle expiry without extending absolute expiry, and returns the rotated credential only in the first-party cookie for allowlisted browser Origins. Portal handoff uses a 60-second high-entropy one-time code whose digest is stored; the target role must already be registered to the source account, and redemption revalidates the role and cannot outlive the source session. Role discovery and onboarding status are derived from the authenticated account's linked profiles.

Profile/address operations are scoped to the user resolved from the active session. Profile DTO bounds remain name 150, phone 10 digits, locality 150, address 500, addressLine1 300, landmark 200, formattedAddress 500 and placeId 255. Address update/default routes return 404 for an address not owned by the session user. Logout revokes the bearer token hash when supplied and clears both the session and admin step-up cookies; legacy body-token fallback remains for the current client contract.


### Buyer

**BuyerController**
| Verb | Path | Purpose |
|---|---|---|
| GET | `/buyers/delivery-estimate` | Estimate delivery |
| GET | `/buyers/products/search` | Search catalogue |
| POST | `/buyers/orders` | Place single-seller order |
| POST | `/buyers/orders/checkout` | Multi-seller checkout |
| POST | `/buyers/orders/{orderId}/cancel` | Cancel buyer order |
| POST | `/buyers/orders/{orderId}/confirm-pickup` | Confirm pickup |
| GET | `/buyers/me/orders` | List buyer orders |
| GET | `/buyers/orders/{orderId}/item-adjustments` | Read item adjustment batches |
| POST | `/buyers/order-adjustments/{batchId}/refund-destination` | Set refund destination |
| GET | `/buyers/orders/{orderId}/track` | Read order tracking |

**BuyerPaymentController**
| Verb | Path | Purpose |
|---|---|---|
| GET | `/buyers/orders/sellers/{sellerId}/payment-options` | Seller payment options |
| GET | `/buyers/orders/checkout-groups/{checkoutGroupId}/payments` | Checkout-group payment state |
| GET | `/buyers/orders/{orderId}/payment` | Order payment state |
| POST | `/buyers/orders/{orderId}/payment/utr` | Submit UPI/transfer reference |
| POST | `/buyers/orders/{orderId}/payment/refund` | Buyer refund-related action |
| GET | `/buyers/orders/issues` | List buyer issues |
| POST | `/buyers/orders/{orderId}/issues` | Create order issue |

**OrderFinancialReadController**
| Verb | Path | Purpose |
|---|---|---|
| GET | `/buyers/orders/{orderId}/financial-summary` | Buyer-scoped immutable financial snapshot summary |
| GET | `/sellers/me/orders/{orderId}/financial-summary` | Seller-scoped immutable financial snapshot summary |

The buyer summary requires an authenticated principal with `ROLE_BUYER` and passes the principal user ID to the read service. The seller summary explicitly reads a bearer token from `Authorization`, requires an active SELLER session and resolves the seller profile before passing seller ID to the read service. Both are owner-scoped; a buyer/seller cannot choose another party's identity in the request.

## Buyer checkout and refund-destination request contracts

**POST `/buyers/orders` — single-seller checkout**

- Authentication: an active session with `ROLE_BUYER`; buyer identity (user ID, name, phone and email) is taken from the authenticated principal. The similarly named buyer fields in the legacy `PlaceOrderRequest` are compatibility fields and do not override the authenticated buyer.
- Request `PlaceOrderRequest`: `buyerName` (required, max 150), `buyerPhone` (required, exactly 10 digits), `buyerEmail` (optional valid email), `deliveryAddress` (required, max 500), `deliveryLocality` (required, max 150), `sellerId` (required compatibility field; actual seller is derived from locked product rows), `subtotal` (required, >=0 compatibility field), `discountAmount` (optional, >=0 compatibility field), `deliveryFee` (optional, >=0 compatibility field), `finalPayable` (required, >=0 compatibility field), `paymentMethod` (required; service allows COD or UPI), `distanceKm` (optional, >=0 but not trusted for route pricing), `deliveryLatitude` (-90..90), `deliveryLongitude` (-180..180), `deliveryPlaceId` (max 255), and non-empty `items`.
- Each `OrderItemRequest`: `productId` (required), `quantity` (required positive integer), optional `negotiatedPrice`, optional `acceptedOfferId`. The service locks product rows in deterministic product-ID order, derives seller and effective price from the products, checks seller approval/store-open/stock/COD eligibility, and accepts a negotiated price only when the referenced seller-accepted offer still matches the buyer/product/seller/chat state. Client totals, seller identity and route distance do not become authoritative order snapshots.
- Delivery uses the configured seller-radius check and server-calculated route tariff; unverified/missing/out-of-radius coordinates are rejected. Stock reservation and order/item persistence share one transaction. `Idempotency-Key` is optional; when supplied it must be 8–100 safe characters and is bound to the authenticated buyer and request hash. Reusing it with a different request conflicts.
- Response: `OrderPlacementResponse` containing `order` (`OrderResponse`) and `deliveryOtp`. The OTP is a string (empty for ordinary delivery response; pickup workflows expose their applicable OTP through their own response path).

**POST `/buyers/orders/checkout` — atomic multi-seller checkout**

- Authentication: active `ROLE_BUYER`; buyer identity is principal-derived. Request `MultiSellerCheckoutRequest`: `deliveryAddress` (required, max 500), `deliveryLocality` (required, max 150), `paymentMethod` (required; COD or UPI), `fulfilmentMode` (optional `DELIVERY` or `STORE_PICKUP`, defaults to DELIVERY), optional `distanceKm` (>=0), optional bounded delivery coordinates, optional `deliveryPlaceId` (max 255), and non-empty `items` using the same `OrderItemRequest` contract.
- The client does not submit seller IDs, buyer identity, product prices, subtotal or totals for this route. The service derives seller grouping from each product, enforces approved/open sellers, stock, seller delivery-radius rules, configured maximum seller count and combined route limit. STORE_PICKUP additionally requires the global store-pickup feature to be enabled. Each seller's product/order writes and the checkout-group lifecycle run within the transaction; failures roll back the grouped checkout.
- Optional `Idempotency-Key` uses the same 8–100 safe-character and buyer/request-hash binding as single-seller checkout.
- Response: `MultiSellerOrderPlacementResponse` with `checkoutGroupId` and `orders[]`, each an `OrderPlacementResponse` containing an `OrderResponse` and string `deliveryOtp`. In `STORE_PICKUP` mode the response carries the persisted per-order pickup OTP; in `DELIVERY` mode the buyer-facing response field is empty while the shared handover OTP remains persisted on the grouped orders for the delivery handover flow.

**POST `/buyers/order-adjustments/{batchId}/refund-destination`**

- Authentication: active buyer principal; the adjustment batch is selected by both `batchId` and authenticated `BUYER_USER_ID`. Only `REFUND_DETAILS_REQUIRED` or `REFUND_READY` batches can accept or replace destination details.
- Discriminated request: `{type: "UPI", upiId}`; `{type: "GPAY", mobileNumber}`; or `{type: "BANK", accountHolderName, accountNumber, ifsc}`.
- All destination fields must be JSON strings; missing/non-string values are rejected rather than stringified or silently truncated. UPI is normalized to lowercase and validated against the service UPI-ID pattern (maximum 128 characters). GPay mobile is normalized to digits (raw input max 20 characters) and must be a valid Indian 10-digit mobile beginning 6–9. Bank holder name is required (max 150), account number has whitespace removed and must contain 6–34 digits (overlong values are rejected, not truncated), and IFSC is uppercased and validated as exactly 11 characters.
- The complete destination object is encrypted at rest; buyer history and seller lists expose masked values. Seller reveal is a separate explicit audited action. Submitting a destination does not initiate a bank/UPI transfer or invoke a payment gateway; seller executes the external refund separately, with the destination version checked when starting it.

### Seller and seller onboarding

**SellerController**
| Verb | Path | Purpose |
|---|---|---|
| GET | `/sellers/me` | Current seller profile |
| PUT | `/sellers/me/address` | Update store address |
| PUT | `/sellers/me/availability` | Update seller availability |
| GET | `/sellers/me/products` | List seller products |
| POST | `/sellers/me/products` | Create product |
| PUT | `/sellers/me/products/{productId}` | Update product |
| DELETE | `/sellers/me/products/{productId}` | Delete product |
| GET | `/sellers/me/orders` | List seller orders |
| GET | `/sellers/me/order-adjustments` | List order adjustments |
| POST | `/sellers/me/orders/{orderId}/unavailable-items` | Mark unavailable order items |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/destination` | Set refund destination |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/start` | Start seller refund workflow |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/complete` | Complete seller refund workflow |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/failed` | Record refund failure |
| POST | `/sellers/me/orders/{orderId}/status` | Update seller order status; cancellation after PICKED_UP is automatically classified as seller-caused and opens a full seller-direct refund request |
| GET | `/sellers/me/discounts` | List discounts |
| POST | `/sellers/me/discounts` | Create discount |
| DELETE | `/sellers/me/discounts/{ruleId}` | Delete discount |

Seller portal routes require a bearer seller session; sellerId is resolved from the active session and never accepted from request bodies. Product, order, discount and adjustment/refund queries are scoped to that seller. Buyer refund destinations remain encrypted and are revealed only by an explicit audited seller action. Seller refund start requires the current buyer destination version; seller-reported completion records a reference but does not call a payment gateway. Marking a refund failed requires explicit `confirmsNoTransfer=true` plus a reason. Seller cancellation after pickup remains seller-caused and opens the seller-direct refund workflow.

**SellerBusinessController**
| Verb | Path | Purpose |
|---|---|---|
| GET | `/sellers/me/purchase-invoices` | List purchase invoices |
  - The seller-owned latest NEEDS_REVIEW invoice directory query delegates to SellerPurchaseInvoiceDirectoryService.
| POST | `/sellers/me/purchase-invoices/{invoiceId}/retry-ocr` | Retry OCR |
| GET | `/sellers/me/purchase-invoices/{invoiceId}` | Read purchase invoice |
  - Seller-scoped invoice header/items/OCR detail projection and receipt classification delegate to SellerPurchaseInvoiceReadService.
| POST | `/sellers/me/purchase-invoices/{invoiceId}/items` | Add invoice item |
| PUT | `/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}` | Update invoice item |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}/skip` | Skip invoice item |
  - Manual item validation/insertion, line review/price projection, seller-scoped skip and completion-state checks delegate to SellerPurchaseInvoiceReviewService.
| POST | `/sellers/me/purchase-invoices/{invoiceId}/post-to-inventory` | Post reviewed invoice to inventory |
  - Confirmed line validation, seller product creation, conditional line-to-product linking and invoice completion delegate to SellerPurchaseInvoiceInventoryService within one transaction.
| POST | `/sellers/me/purchase-invoices/{invoiceId}/complete-review` | Complete invoice review |
| GET | `/sellers/me/commercial-terms` | Read seller commercial terms |
  - Commercial terms and commission ledger read projections delegate to SellerCommercialReadService; seller session ownership remains in the controller.
| GET | `/sellers/me/subscription-invoices` | List subscription invoices |
  - Requires an active SELLER bearer session; the seller profile is resolved from the authenticated stable userId and the read service filters by that sellerId. The response includes period, amount, status, due date and external payment reference fields. This is a read-only invoice history; it does not initiate or mark a payment.
| GET | `/sellers/me/commission-ledger` | Read seller commission ledger |

**SellerDocumentController**
| Verb | Path | Purpose |
|---|---|---|
| POST | `/sellers/me/documents` | Seller multipart document upload |
| GET | `/sellers/me/documents` | Seller-owned document metadata list |
| GET | `/admin/sellers/{sellerId}/documents` | Admin document metadata list |
| GET | `/admin/sellers/{sellerId}/documents/{documentId}` | Admin clean document attachment download |
| POST | `/admin/sellers/{sellerId}/documents/{documentId}/scan` | Trigger document malware rescan |
| POST | `/admin/sellers/{sellerId}/documents/{documentId}/verification` | Admin document verification/rejection |

Seller upload and metadata routes require an active SELLER bearer session and resolve sellerId from the authenticated stable userId. Upload accepts only GST_CERTIFICATE/FSSAI_CERTIFICATE/SHOP_FRONT_PHOTO/SHOP_INTERIOR_PHOTO/TRADE_LICENSE/UDYAM_CERTIFICATE, files from 1 byte to 5 MB, PDF/JPEG/PNG MIME types with matching file signatures, and sanitized filenames. With malware scanning enabled (default), new files are quarantined until ClamAV returns CLEAN; scanner failure/indeterminate results remain quarantined. If the admin explicitly disables scanning, the service marks files NOT_SCANNED and allows access only while that configuration remains disabled. Seller metadata never includes binary document bytes.

Admin document list/download/scan/verification require ROLE_ADMIN through `/admin/**` plus AdminMfaFilter step-up. Download requires a composite sellerId+documentId match and a CLEAN scan (or NOT_SCANNED while scanning is disabled); quarantined/failed/infected files return 423. Attachments use a sanitized filename, stored allowlisted MIME type, `Cache-Control: no-store, private` and `X-Content-Type-Options: nosniff`. Verification accepts VERIFIED/REJECTED; rejection requires a nonblank reason of 1–1,000 characters. The audit actor is the authenticated `UserEntity.userId`, never `Authentication.getName()` or request data.

**SellerApplicationController**
| Verb | Path | Purpose |
|---|---|---|
| POST | `/seller-applications/self` | Create self-service application |
  - Verified seller identity projection, editable-application resume/create, access-token rotation/hash/expiry and audit write delegate to SellerApplicationCommandService; controller retains active SELLER session enforcement.
| GET | `/admin/seller-applications` | Admin application list |
  - Search/status filtering, SQL projection and bounded newest-first result read delegate to SellerApplicationDirectoryService.
| POST | `/admin/seller-applications` | Admin create application |
| GET | `/admin/seller-applications/{id}` | Admin application detail |
  - Application JSON/status projection and hashed continuation-token validation delegate to SellerApplicationReadService; admin routes remain protected by `/admin/**`.
| PUT | `/admin/seller-applications/{id}` | Admin update application |
| PUT | `/seller-applications/{id}` | Applicant-token application update |
  - Admin create/update and applicant-token update persistence, verified-contact immutability, state reopening and audit writes delegate to SellerApplicationCommandService.
  - Admin create, update, upload, submit and status-transition audit actors are taken from the authenticated `UserEntity.userId`; malformed ADMIN principals are rejected rather than persisting `Authentication.getName()`.
| GET | `/seller-applications/{id}` | Applicant-token application read |
  - The service validates the hashed, time-limited X-Seller-Application-Token using constant-time comparison and removes token metadata from the response.
| GET | `/admin/seller-applications/{id}/documents` | Admin application documents |
| GET | `/seller-applications/{id}/documents` | Applicant application documents |
| POST | `/admin/seller-applications/{id}/documents` | Admin upload application document |
| POST | `/seller-applications/{id}/documents` | Applicant upload application document |
  - Document upload (quarantine insert, malware scan state, audit) and metadata listing delegate to SellerApplicationReviewService; applicant token and post-submission editability checks remain in controller.
| POST | `/admin/seller-applications/{id}/submit` | Admin submit application |
| POST | `/seller-applications/{id}/submit` | Applicant submit application |
  - Shared submission validation, clean document gates, seller agreement/verified lead requirement, state transition and audit write delegate to SellerApplicationSubmissionService. The service owns the transaction; the controller does not wrap the submission in a separate transaction.
| PATCH | `/admin/seller-applications/{id}/status` | Admin status transition |
  - Status transition matrix, required reason, clean/verified document approval gates, lead conversion and audit writes delegate to SellerApplicationStatusService; ROLE_ADMIN remains in controller/security.

**SellerApplicationReviewController**
- GET `/admin/seller-applications/{id}/audit`
- PATCH `/admin/seller-applications/{id}/assignment`
- PATCH `/admin/seller-applications/{id}/documents/{documentId}/review`
- GET `/admin/seller-applications/{id}/documents/{documentId}/download`

All four operations require ROLE_ADMIN through `/admin/**` and the existing AdminMfaFilter session-bound step-up. Assignment and document-review audit actors are resolved from the authenticated `UserEntity.userId` (not `Authentication.getName()` or request data). Audit reads require an existing application and return at most 200 newest-first entries. Assignment accepts an optional `assignedTo`; a nonblank value must identify an active administrator account, while null/blank clears the assignment. Document review accepts only VERIFIED or REJECTED; rejection requires a nonblank reason up to 1,000 characters, and verification is allowed only when the document malware scan status is CLEAN. Both operations write application audit events transactionally.

Document download scopes by both application ID and document ID and is available only after the scan status is CLEAN; missing/foreign documents return 404 and quarantined/failed documents return 409. The response is an attachment with the stored MIME type, a sanitized filename, `X-Content-Type-Options: nosniff` and `Cache-Control: no-store`.

**SellerOnboardingLeadController**
- POST `/seller-registration/leads`
- POST `/seller-registration/leads/{leadId}/send-contact-otps`
- POST `/seller-registration/leads/{leadId}/verify-contact`
- POST `/seller-registration/leads/{leadId}/callback`

These four assisted seller-onboarding routes are intentionally public and explicitly allowlisted in SecurityConfig; they do not create an authenticated account or seller profile. Lead creation normalizes email with Locale.ROOT and phone to digits (removing an India 91 prefix), validates ownerName/email/phone lengths and applies independent 3/hour rate limits to combined contact, email and phone. Existing lead reuse does not overwrite applicant name before contact verification.

Contact OTP send validates UUID leadId and is limited to 3/hour per lead; OTP values are never returned. Contact verification validates UUID/body and is limited to 10 attempts per lead per 15 minutes; at least one enabled channel must actually verify, disabled channels do not count as verified, and lead states cannot replay/backtrack after advancing. Callback requests validate UUID and are limited to 2/day per lead; service requires CONTACT_VERIFIED plus explicit consent, preferredTime <=120 characters, and only one callback request.

**SellerRegistrationOtpConfigController**
- GET `/seller-registration/otp-settings` and legacy alias `/registration/otp-settings`: public, no session required; returns only `emailOtpRequired` and `mobileOtpRequired`, never internal audit metadata.
- GET `/admin/seller-registration/otp-settings`: ADMIN plus AdminMfaFilter step-up; returns current `emailOtpEnabled`, `mobileOtpEnabled`, `updatedBy`, `updatedAt`.
- GET `/admin/seller-registration/otp-settings/history?limit=20`: ADMIN plus step-up; returns `{items}` newest-first; limit defaults to 20 and is clamped to 1–50.
- PUT `/admin/seller-registration/otp-settings`: ADMIN plus step-up; accepts required booleans `emailOtpEnabled` and `mobileOtpEnabled`; at least one channel must remain enabled. Actor is derived from the authenticated session. A changed setting writes a before/after audit row and updates the global config in one transaction; an unchanged request is a no-op without a new audit row.

**SellerServiceAreaController**
- GET `/seller-service-area`: public read used by seller onboarding and admin configuration; returns `centerLatitude`, `centerLongitude`, `radiusKm`, `enabled`, `version`, `updatedAt`. Missing configuration returns 503.
- PUT `/seller-service-area`: controller explicitly requires ROLE_ADMIN and accepts `UpdateServiceAreaRequest(centerLatitude, centerLongitude, radiusKm, enabled)`. Latitude must be -90..90, longitude -180..180, (0,0) is rejected, and radius must be >0 and <=100 km. Coordinates are stored to 7 decimal places and radius to 2. Each successful update increments the config version and writes a history snapshot transactionally; actor is derived from the authenticated UserEntity principal. SecurityConfig explicitly requires ROLE_ADMIN and AdminMfaFilter requires a fresh session-bound step-up for this PUT despite the public route's shared path; missing or stale step-up returns 403 with `ADMIN_MFA_REQUIRED`. The GET remains public; the controller's explicit ROLE_ADMIN guard also remains in place. **SellerRegistrationDraftController**: GET, PUT and DELETE `/sellers/me/draft`; all operations require an authenticated bearer session and derive userId from AuthService (no role restriction, because any authenticated account may prepare a seller application). PUT requires a nonempty JSON object, currentStep 1–4 and serialized safe JSON <=100,000 characters. The service recursively strips OTP/token/password/secret/session/cookie/authorization and file/image/photo/base64/dataURL/binary/document payload fields at every nested map/list depth. The wizard restores only steps 1–4 and uploaded files must be re-selected; drafts are deleted after successful application submission.

## Seller application continuation and document-review contracts

**Self-service entry and continuation**

- POST `/seller-applications/self` requires an active SELLER bearer session. Request details include `ownerName`, `email`, `phone` and `shopName`; owner/shop are required and max 150 characters, email is required/valid/max 254, and phone normalizes to exactly 10 digits. The server overwrites email and phone with the verified user profile. It creates or resumes only DRAFT/IN_PROGRESS/ACTION_REQUIRED applications, returns `applicationId`, `status: IN_PROGRESS` and a one-time `sellerAccessToken`, and stores only the token hash with a 30-day expiry.
- GET/PUT `/seller-applications/{id}` and GET/POST `/seller-applications/{id}/documents` use the `X-Seller-Application-Token` capability header. The server compares SHA-256 token digests in constant time, enforces expiry, and never returns token hash/expiry metadata. PUT merges application details, preserves linked verified email/phone, and is allowed only in DRAFT, IN_PROGRESS or ACTION_REQUIRED. SUBMITTED, UNDER_REVIEW, APPROVED and REJECTED are read-only.
- POST `/seller-applications/{id}/documents` is multipart with `documentType` and `file`. Types are GST_CERTIFICATE, FSSAI_CERTIFICATE, SHOP_FRONT_PHOTO, SHOP_INTERIOR_PHOTO, TRADE_LICENSE and UDYAM_CERTIFICATE. PDF/JPEG/PNG only, 1 byte–5 MiB, MIME/signature must match. Malware scanning fails closed: non-clean/unavailable scans remain unavailable for download/verification. The seller may upload only while the application is editable. GET documents returns metadata only; document bytes require the separate authorized admin download route.
- POST `/seller-applications/{id}/submit` requires a non-null body containing `{agreementAccepted: true}` and the continuation token; a missing/null body returns 400. Status must be DRAFT or IN_PROGRESS; owner/shop/email/10-digit phone are validated; a verified onboarding lead must be linked; the latest required shop-front document must be clean, and GST/FSSAI documents are required and clean when those numbers are supplied. Submission changes status to SUBMITTED and appends an audit event. Admin approval later requires the required documents to be both CLEAN and VERIFIED.
- Application create/resume locks the authenticated user row to serialize concurrent first creation. Applicant edits, submission, admin status transitions, assignment and document uploads serialize on the application row; seller edits/uploads recheck editable status under that lock. This prevents an applicant update racing an admin submission/approval and reopening a terminal application.

**Admin CRM and review**

- GET `/admin/seller-applications?search=&status=` returns the filtered directory; POST creates a DRAFT and returns the one-time continuation token; GET/PUT `/admin/seller-applications/{id}` read/update CRM details; POST `/admin/seller-applications/{id}/documents` uploads documents; GET documents returns metadata; POST `/admin/seller-applications/{id}/submit` submits a CRM-created application after validation.
- PATCH `/admin/seller-applications/{id}/status` accepts UNDER_REVIEW, ACTION_REQUIRED, APPROVED or REJECTED (status is trimmed and case-normalized). ACTION_REQUIRED and REJECTED require a nonblank reason; any supplied reason is limited to 1,000 characters. Allowed transitions are SUBMITTED→UNDER_REVIEW/ACTION_REQUIRED/REJECTED; UNDER_REVIEW→ACTION_REQUIRED/APPROVED/REJECTED; ACTION_REQUIRED→UNDER_REVIEW/REJECTED; REJECTED→ACTION_REQUIRED. APPROVED requires the latest shop-front photo, plus GST/FSSAI documents when applicable, to be both malware-clean and admin-verified.
- PATCH `/admin/seller-applications/{id}/assignment` assigns only to an active administrator; PATCH `/admin/seller-applications/{id}/documents/{documentId}/review` accepts VERIFIED or REJECTED, requires a reason for rejection, and cannot verify a non-CLEAN file. GET audit is newest-first and bounded; document download is available only for CLEAN files.

### Delivery and tracking

**DeliveryController**
- GET `/delivery/me`
- PUT `/delivery/me/availability`
- GET `/delivery/jobs/available`
- GET `/delivery/jobs/mine`
- POST `/delivery/jobs/{orderId}/claim`
- POST `/delivery/jobs/checkout/{checkoutGroupId}/claim`
- POST `/delivery/jobs/{orderId}/confirm-pickup`
- POST `/delivery/jobs/{orderId}/resend-otp`
- POST `/delivery/jobs/{orderId}/verify-otp`

**DeliveryTrackingController**
- POST `/tracking/delivery/{agentId}/location`
- GET `/tracking/orders/{orderId}`

### Daily Help / professional

**DailyHelpController**
- GET `/daily-help/services`
- POST `/daily-help/bookings`
- GET `/daily-help/availability`
- POST `/daily-help/professionals/register`
- GET `/daily-help/professionals/by-phone/{phone}`
- POST `/daily-help/professionals/{professionalId}/availability`
- GET `/daily-help/professionals/{professionalId}/slots`
- POST `/daily-help/professionals/{professionalId}/slots`
- DELETE `/daily-help/professionals/{professionalId}/slots/{slotId}`
- GET `/daily-help/professionals/{professionalId}/jobs/available`
- POST `/daily-help/professionals/{professionalId}/jobs/{bookingId}/accept`
- GET `/daily-help/professionals/{professionalId}/jobs`
- GET `/daily-help/professionals/{professionalId}/earnings`
- GET `/daily-help/bookings`
- GET `/daily-help/bookings/latest`
- POST `/daily-help/bookings/{bookingId}/cancel`
- GET `/daily-help/bookings/{bookingId}`
- POST `/daily-help/bookings/{bookingId}/status`
- POST `/daily-help/bookings/{bookingId}/start`
- POST `/daily-help/bookings/{bookingId}/complete`

Daily Help public catalogue and slot availability reads do not require a session. Booking creation requires a BUYER session and the request phone must match the authenticated account; buyer name/phone are overwritten from that session. Buyer booking list/latest reads require the same session phone and BUYER authority. Professional registration and by-phone lookup require an authenticated account and bind the phone to that account. Every professional slot/job/availability/earnings operation requires ROLE_PROFESSIONAL and verifies the path professionalId against the phone-linked profile; booking mutations additionally verify the professional is assigned to the booking.

Professional availability accepts AVAILABLE, OFFLINE and the legacy UNAVAILABLE alias (normalized to offline), preserving the existing mobile provider client. Buyer booking duration is 1–12 hours in quarter-hour increments; slots reject overlaps and insufficient remaining availability. Start OTP is one-use/replay-safe; completion requires customer OTP or a reasoned, audited override. Buyer cancellation is limited to the buyer's own future booking before service starts.


### Negotiation

**NegotiationChatController**
- GET `/negotiations`
- POST `/negotiations`
- GET `/negotiations/notifications`
- POST `/negotiations/notifications/{notificationId}/read`
- POST `/negotiations/{chatId}/messages`
- POST `/negotiations/{chatId}/offers/{offerId}/respond`

Negotiation chat operations require an authenticated BUYER or SELLER active session. Buyer lists and notifications are scoped to authenticated buyer email; seller lists and notifications are scoped to the authenticated approved store. Opening a chat requires BUYER role and a product resolving to an approved seller; it creates a private draft only, without offer, expiry or seller notification until the buyer sends a message/offer. Messages require text or an offer and are limited to 2000 characters. Offer responses accept only supported ACCEPT/REJECT/COUNTER transitions and verify chat, offer and participant ownership. Notification reads and mark-read writes are scoped to the authenticated recipient and active role.

## Negotiation chat request contracts

All `/negotiations` operations require an authenticated `UserEntity` principal and an active BUYER or SELLER role. The role is authorized against the session authorities; it is not inferred from the account's primary profile. Buyer reads/mutations are scoped to the authenticated buyer email. Seller operations resolve an APPROVED seller store from the authenticated account email and are scoped to that seller. The `role` query parameter or `X-Active-Role` header selects the requested session role but cannot grant a role the session does not hold.

- GET `/negotiations?role=BUYER|SELLER`: returns chat summaries for the active participant. Expired pending conversations are transitioned to EXPIRED as part of the read path. Default role is BUYER.
- POST `/negotiations`: `OpenChatRequest(productId, startingOfferPrice?, openingMessage?)`. `productId` is required; optional `openingMessage` is max 1,000 characters. The legacy `startingOfferPrice` property is accepted in the record but is not used to create an offer. The product row is locked; seller must be APPROVED. Opening creates/reuses a private buyer/product conversation only; it does not create a price offer, message, expiry window or seller notification.
- GET `/negotiations/notifications?role=BUYER|SELLER`: returns unread notification id, chatId, eventType, message and createdAt, scoped to the authenticated recipient email and role.
- POST `/negotiations/notifications/{notificationId}/read`: uses `X-Active-Role` (default BUYER), marks only a notification matching notification ID, recipient email and role; returns 204.
- POST `/negotiations/{chatId}/messages`: `SendMessageRequest(text, offerPrice?)`. At least one of text or offerPrice is required; text max 2,000 characters. Offer price, when supplied, must be positive, have at most two decimal places and not exceed twice the current effective product price. Chat participant and active role are checked; a chat row lock serializes lifecycle changes. An offer creates a 24-hour response window and notifies the other participant; a text-only message does not create an offer or reset the offer lifecycle.
- POST `/negotiations/{chatId}/offers/{offerId}/respond`: `RespondOfferRequest(action, counterPrice?)`. Action is required and must be ACCEPT, REJECT or COUNTER. COUNTER requires a valid positive counterPrice with at most two decimal places and no more than twice the current effective price. Only the other participant may answer a pending offer; an offer must belong to the specified chat and remain PENDING. The chat lifecycle and offer rows are locked to serialize decisions; accepted offers close competing pending offers.
- Checkout validates accepted offer identity, buyer, seller, product, current agreed price and status again before using a negotiated cart price. The offer cannot be replayed after purchase; a successful checkout closes the bargaining conversation as CLOSED_PURCHASED.

### Admin order operations

**AdminOrderController**
- Read-only order directory, event history, internal-note listing and refund-list queries delegate to AdminOrderReadService. Internal-note creation and buyer/contact/address detail edits delegate to AdminOrderSupportService. Checkout-group cancellation/stock restoration delegate to AdminOrderFulfillmentService. Item quantity, inventory and total recalculation delegate to AdminOrderItemService. Refund request and processing, including snapshot-basis validation and commission-ledger reversal, delegate to transactional AdminOrderRefundService. Root-admin authorization remains in the controller.
- PATCH `/admin/orders/{orderId}`
- POST `/admin/orders/{orderId}/cancel`
- PUT `/admin/orders/{orderId}/items`
- GET `/admin/orders/{orderId}/history`
- GET `/admin/orders/{orderId}/notes`
- POST `/admin/orders/{orderId}/notes`
- GET `/admin/orders/{orderId}/refunds`
- POST `/admin/orders/{orderId}/refunds`
- POST `/admin/orders/{orderId}/refunds/{refundId}/processed`

### Admin platform operations

**AdminController** routes:
- GET `/admin/buyers`, `/admin/sellers`, `/admin/delivery`
- PATCH `/admin/sellers/{sellerId}`, `/admin/buyers/{userId}`
- GET `/admin/analytics/demand-trends`, `/admin/analytics/search-trends`
- GET `/admin/sellers/pending`; POST `/admin/sellers/{sellerId}/approve`, `/admin/sellers/{sellerId}/reject`
- GET `/admin/delivery/pending`; POST `/admin/delivery/{agentId}/approve`, `/admin/delivery/{agentId}/reject`
- GET `/admin/daily-help/helpers`; POST `/admin/daily-help/helpers/{professionalId}/verification`, `/admin/daily-help/helpers/{professionalId}/availability`
  - The helpers directory read is delegated to DailyHelpService.getAllProfessionalsForAdmin(); the controller retains the existing /admin/** security boundary and response DTO.
- GET/PUT `/admin/daily-help/configuration`
- GET/PUT `/admin/returns/policies`
- GET/POST `/admin/daily-help/services`; PUT `/admin/daily-help/services/{serviceId}`
- GET `/admin/accounts`; POST `/admin/accounts/{userId}/status`, `/admin/accounts/{userId}/revoke-sessions`; GET `/admin/accounts/{userId}/audit`
- GET/PUT `/admin/delivery/configuration`
  - Admin GET returns the current `DELIVERY_CONFIGURATION` read model (delivery radius, batch capacity, route limits, customer charges, rider payouts, pickup/OTP/ETA flags, route-capacity controls and `updatedAt`). Admin PUT validates required numeric/boolean fields and optional route-capacity fields, persists the full configuration transactionally, and returns the same read model. Existing `/admin/**` role boundary and runtime delivery consumers are unchanged.
- POST `/admin/sellers/{sellerId}/location`

All AdminController routes above require ROLE_ADMIN through `SecurityConfig /admin/**` and a fresh session-bound admin step-up token through `AdminMfaFilter` (except the MFA bootstrap/status routes listed below). Admin seller profile editing and buyer contact editing additionally require the authenticated principal's root-admin `isAdmin=1` flag. The server derives the audit actor from the authenticated session; actor IDs/emails are never accepted from request bodies.

Buyer/seller/delivery directories and analytics are read-only service projections. Seller approval requires a verified shop-front photo, plus a verified GST certificate when a GST number is supplied and an FSSAI certificate for food/grocery-related sellers; missing compliance evidence returns 409 without approval. Delivery partner approval/rejection changes only the partner status to ACTIVE/REJECTED. Seller profile edits validate required values and length/phone bounds and append an admin audit record.

The account directory accepts an optional case-insensitive `search` over account identity and linked role names; it returns role/status metadata, not session credentials. Buyer profile PATCH validates buyer target role, name/email/10-digit phone/address bounds and email/phone uniqueness; it audits actual changes. Account status POST accepts ACTIVE/SUSPENDED/REVOKED, requires a reason for non-ACTIVE states, prevents self/protected-root-account changes, revokes sessions for suspended/revoked accounts and appends an audit event. Session-revoke POST deletes only the target account's sessions and records the actor/action; account-audit GET returns newest-first audit events and 404 for a missing target.

Seller location POST accepts paired finite latitude/longitude within geographic bounds; verification requires coordinates, while rejection requires a nonblank reason up to 500 characters. The service persists the location decision and append-only actor audit in one transaction. Delivery configuration GET returns the current configuration projection; PUT validates required numeric/boolean fields and optional route-capacity settings before transactional persistence, preserving the existing runtime configuration contract.

**AdminMfaController**
- GET `/admin/mfa/status`
- POST `/admin/mfa/enroll`, `/admin/mfa/confirm`, `/admin/mfa/verify`

Admin MFA setup and step-up routes are available only to authenticated administrators (`/admin/**` requires ROLE_ADMIN). GET `/admin/mfa/status` reports whether TOTP is enabled and whether the current session has a valid step-up token; its optional correlation ID is restricted to safe characters and echoed in the response. POST `/admin/mfa/enroll` creates an encrypted, disabled TOTP factor and returns the one-time setup secret/otpauth URI. POST `/admin/mfa/confirm` verifies an unused TOTP counter, enables the factor, returns ten one-time recovery codes and sets a session-bound step-up cookie. POST `/admin/mfa/verify` accepts a TOTP or one-time recovery code and refreshes that cookie.

The `__Host-ku_admin_stepup` cookie is HttpOnly, Secure, SameSite=Lax, Path=/ and valid for 10 minutes. TOTP secrets are encrypted with AES-GCM using a key derived from the server JWT secret; recovery codes and step-up/session tokens are stored as hashes. TOTP counters and recovery codes are consumed once. `AdminMfaFilter` exempts only the four MFA setup/status paths; every other `/admin/**` request requires a fresh step-up token bound to the current authenticated session and otherwise returns `ADMIN_MFA_REQUIRED` (403). The AdminMfaGate UI performs the same-origin requests and does not persist the setup secret or recovery codes.


**AdminSellerCommercialController**
- PUT `/admin/sellers/{sellerId}/commercial-terms`
- POST `/admin/sellers/subscription-invoices/generate`
- GET `/admin/sellers/subscription-invoices`
- POST `/admin/sellers/{sellerId}/subscription-invoices/{invoiceId}/record-payment`

Admin seller commercial-term and subscription-invoice routes require ROLE_ADMIN and a fresh AdminMfaFilter step-up. PUT `/admin/sellers/{sellerId}/commercial-terms` accepts `pricingModel`, `commissionRate`, `monthlyFee` and optional `effectiveFrom`; the service validates COMMISSION/SUBSCRIPTION/HYBRID terms, verifies seller existence, defaults the effective date in Asia/Kolkata and persists an effective-dated Oracle MERGE. POST `/admin/sellers/subscription-invoices/generate` accepts optional `periodStart`, defaults to the current IST month and creates idempotent subscription invoices plus matching subscription ledger entries for approved sellers with eligible SUBSCRIPTION/HYBRID terms. GET `/admin/sellers/subscription-invoices` optionally filters by sellerId; without it the admin sees the full invoice directory.

POST `/admin/sellers/{sellerId}/subscription-invoices/{invoiceId}/record-payment` records an externally received payment only; it does not initiate a transfer. It accepts method UPI/BANK_TRANSFER/CASH/OTHER and a 4–100 character external reference, locks the seller-scoped ISSUED invoice, appends a negative PAYMENT ledger entry and marks the invoice PAID. Duplicate payment references return 409. No active admin UI caller was located for these four admin routes; the admin endpoints are retained for explicit governed operations. Seller self-service commercial-term and subscription-invoice reads remain separate seller-owned routes.


**SellerBillingController / SellerBillingCompletionController**
- GET `/sellers/me/billing`; POST `/sellers/me/prepaid-topups`
  - The seller billing summary projection (prepaid balances, charges, invoices, top-ups and outstanding values) delegates to SellerBillingSummaryService; seller session ownership is resolved in the controller.
- GET `/sellers/me/billing/invoices`, `/sellers/me/billing/invoices/{invoiceId}`, `/sellers/me/billing/invoices/{invoiceId}/pdf`
  - All three routes require an active SELLER bearer session and resolve sellerId from the authenticated stable userId; invoiceId access is scoped to that seller.
  - Invoice list/detail read models include `CREDIT_NOTE_AMOUNT`, `DEBIT_NOTE_AMOUNT` and `OUTSTANDING_AMOUNT`; the original statement total remains unchanged.
  - PDF download renders only the seller-owned invoice and lines, labels the document a commercial statement (not a statutory GST/tax invoice), sanitizes the attachment filename, and sends `Cache-Control: no-store` plus `X-Content-Type-Options: nosniff`.
- GET `/sellers/me/billing/payment-instructions`
  - Active instruction reads and admin instruction replacement/deactivation writes delegate to SellerBillingInstructionsService; seller-session and ROLE_ADMIN checks remain in the controller, and the deactivate-then-insert sequence remains transactional.
- POST `/sellers/me/prepaid-topups/{topupId}/proof`, `/sellers/me/prepaid-topups/{topupId}/resubmit`
  - Payment-proof size/MIME/signature checks, SHA-256 calculation, pending-top-up seller ownership check and proof blob insert delegate to SellerPrepaidTopupProofService.
  - Seller resubmission and admin request-for-information state transitions delegate to SellerPrepaidTopupReviewService; seller ownership and ROLE_ADMIN checks remain in the controller.
- POST `/sellers/me/purchase-invoices/{invoiceId}/... ` operations are in SellerBusinessController (see above).
- Admin billing: GET `/admin/seller-billing/topups` (directory filtering/read projection delegate to SellerPrepaidTopupDirectoryService); POST `/admin/seller-billing/topups/{topupId}/decision` and seller POST `/sellers/me/prepaid-topups` (submission/verification, prepaid ledger credit, invoice allocation and credit-policy recording delegate to SellerPrepaidTopupService); GET `/admin/seller-billing/topups/{topupId}/proofs` and `/.../{proofId}`; POST `/admin/seller-billing/topups/{topupId}/decision`, `/request-info`; POST `/admin/seller-billing/invoices/generate`; PUT `/admin/seller-billing/payment-instructions`; PUT `/admin/seller-billing/sellers/{sellerId}/platform-fee` (creates an inactive DRAFT; body includes model, value, effectiveFrom, changeReason, evidenceReference; `active` is ignored); POST `/admin/seller-billing/sellers/{sellerId}/adjustments`; POST `/admin/seller-billing/invoices/{invoiceId}/credit-notes` and `/admin/seller-billing/invoices/{invoiceId}/debit-notes`.
  - Admin billing generation and platform-fee proposal require ROLE_ADMIN plus the existing AdminMfaFilter step-up. Invoice generation accepts only the first day of a closed India-local month and is idempotent per seller/period; it includes unbilled commission, reversal, platform and delivery ledger sources, while the email outbox remains PENDING because no delivery provider is configured.
  - Seller platform-fee proposals require FIXED/PERCENTAGE, bounded value/precision, change reason and evidence reference. They are always saved as unapproved/inactive DRAFT regardless of the request `active` field. Financial configuration audit actor and top-up decision actor are resolved from the authenticated `UserEntity.userId`, not `Authentication.getName()`.
  - Request-info/resubmission and prepaid adjustment state/ledger writes delegate to SellerPrepaidTopupReviewService and SellerPrepaidAdjustmentService; admin/seller session and ownership checks remain in the controller. Payment-instruction, proof, adjustment and credit-note services own their write transactions.
  - Payment-instruction, request-info, adjustment and credit-note audit actors are resolved from the authenticated `UserEntity.userId`; malformed ADMIN principals are rejected before the service is called.

**AdminSellerFinancialReconciliationController**
- GET `/admin/seller-financial-reconciliation/sellers`
- GET `/admin/seller-financial-reconciliation/sellers/{sellerId}/orders`
- GET `/admin/seller-financial-reconciliation/sellers/{sellerId}/summary`
- GET `/admin/seller-financial-reconciliation/sellers/{sellerId}/issues`
- GET `/admin/seller-financial-reconciliation/sellers/{sellerId}/orders/{orderId}`
- GET `/admin/seller-billing/sellers/{sellerId}/invoices/preview`
- POST `/admin/seller-billing/sellers/{sellerId}/invoices`
- GET `/admin/seller-billing/invoices/{invoiceId}/pdf`
- GET `/admin/seller-billing/invoices/{invoiceId}/email-status`

**AdminFinancialConfigurationController**
- GET `/admin/financial-configuration`
- POST `/admin/financial-configuration/delivery-commission`
- POST `/admin/financial-configuration/seller-tax-profiles`
- POST `/admin/financial-configuration/tax-rules`
- POST `/admin/financial-configuration/buyer-platform-fee-rules`
- POST `/admin/financial-configuration/ku-tax-profiles`
- POST `/admin/financial-configuration/delivery-classifications`
- POST `/admin/financial-configuration/{configurationType}/{configurationId}/decision`

Financial configuration authoring routes require ROLE_ADMIN and retain a controller-level authorization check. The GET returns the bounded governance projections and explicit inactive-feature notice. POST draft routes accept the corresponding typed request DTOs and always create inactive/unapproved drafts with server-derived actor attribution and append-only audit records. Seller tax-profile drafts lock the target seller and reject overlapping effective dates; tax rules validate tax-component splits; buyer fee drafts currently support fixed/percentage models only; KU legal/tax profiles remain unverified drafts; delivery classification rejects the unsupported SELLER_SUPPLIED model. The decision route locks the target configuration row, accepts APPROVE/REJECT plus a reason and evidence reference, is idempotent for repeated decisions and never activates the rule.

POST `/admin/financial-configuration/delivery-commission` accepts `rate`, `changeReason` and `evidenceReference`. The rate must be numeric, at least 0 and below 100, with no more than four decimal places; reason and evidence are mandatory. The request parsing, validation, singleton configuration update and financial audit insert are owned by `AdminFinancialConfigurationService` in one transaction. Existing order financial snapshots are not rewritten.


**AdminSellerFinancialReportsController**
- GET `/admin/seller-financial-reports/summary`

### Privacy and analytics

**PrivacyComplianceController**
- GET `/privacy/notice-metadata`
- POST `/me/privacy/notice-acknowledgement`
- POST/GET `/me/privacy/requests`
- GET/PUT `/admin/privacy/requests` and `/admin/compliance/requirements`

Privacy notice metadata is public. Acknowledgement and data-rights request creation/history require an authenticated session and derive userId from the session principal; null acknowledgement/request bodies return 400. Admin privacy queue/update and compliance configuration require ROLE_ADMIN plus fresh AdminMfaFilter step-up and controller-side admin verification; actor userId comes from the session. Null admin update bodies and empty/null compliance-setting maps return 400. Request type, details length, due date, resolution note, compliance allow-list and minor-registration safeguards remain service validated and audited.

**SearchAnalyticsController**
- POST `/analytics/search`
  - Query normalization, authenticated-principal attribution, IP/user rate limiting and persistence are delegated to SearchAnalyticsService; client-supplied userId is ignored.

**HealthController**
- GET `/health/live`, `/health` and `/health/ready`.

### Health probes

**HealthController** exposes public GET `/health/live` (process liveness only; does not acquire a database connection) and GET `/health` plus `/health/ready` (database readiness; obtains a connection and calls `isValid(3)`). Liveness returns service/status/probe/timestamp. Readiness returns service/commit/timestamp/status/database and returns 503 with `DEGRADED`/`UNAVAILABLE` when connection acquisition or validation fails. SQL exception details, credentials and connection strings are not returned; the handler does not perform a separate Flyway migration-state query.

### Staging-only test support

Controllers present in source include `E2eAuthController`, `E2eFixtureController`, `E2eOtpController` and `E2eRunCleanupController`. These are E2E-only support routes, not customer API contracts. Although the outer `/e2e/**` Spring Security matcher is `permitAll`, each controller enforces its own fail-closed guard.

- `POST /e2e/auth/token`: requires `E2E_FLOW_AUTH_ENV=staging`, a configured 32+ character `X-E2E-Flow-Token` compared in constant time, and an identifier in `E2E_FLOW_AUTH_IDENTITIES`. Optional run IDs are validated by E2eRunTagging. The returned application session token is distinct from the shared flow secret and the response is no-store.
- `POST /e2e/fixtures/prepare/{runId}`, `/portal-handoff-expiry-cleanup/{runId}` and `/rate-limit-probe/{runId}`: require E2eRunTagging staging/strong-secret/run-ID authorization. Fixture preparation only uses existing approved seller, active/available delivery and verified/available professional profiles linked to the same allowlisted staging identity. The secondary rollback seller requires a deterministic run-owned suspended, unverified, non-admin synthetic owner to satisfy the existing immutable role-profile FK; no configured user is created, modified or promoted. Expiry cleanup deletes expired handoffs only. The rate-limit probe confirms the second request is rejected and always clears its synthetic bucket.
- `GET /e2e/otp/ready` and `/latest`: use the separate `E2E_OTP_CAPTURE_ENV=staging`, safely enabled OTP capture service, configured allowlist and 32+ character `X-E2E-OTP-Token`. The readiness endpoint returns no OTP. Latest consumes the captured OTP once and it expires after 180 seconds; responses are no-store.
- `POST /e2e/cleanup/{runId}`: requires the flow-token run guard and only deletes records tagged to that run plus the exact deterministic synthetic rollback owner linked to its run-owned seller. The transactional cleanup service serializes cleanup, preflights orders/bookings/chats/products/services/slots/sellers and the exact rollback-owner identity, marker and absence of unrelated role/session/address/order references, then aborts before the first write if any tagged relationship is unsafe; it restores stock once and releases run-owned slots before deleting.

These operations can create or delete synthetic data. Never invoke them against an unverified database or non-staging environment.

## Detailed request/response contracts: explicitly verified examples

The following examples are deliberately limited to endpoints whose method body has been inspected on this baseline. They are not generic shapes for other routes.

### GET /admin/seller-financial-reconciliation/sellers

**Auth:** ADMIN.  
**Query:** optional `q`; trimmed and uppercased; maximum 100 characters. Empty query returns first 50 sellers ordered by store name and seller ID; non-empty search matches seller ID, store name, owner name or email; max 50.

**Response:** JSON array of JDBC row maps with keys `SELLER_ID`, `STORE_NAME`, `OWNER_NAME`, `EMAIL`, `GST_NUMBER`, `STATUS`. No request body.

### GET /admin/seller-financial-reconciliation/sellers/{sellerId}/orders

**Auth:** ADMIN.  
**Query:** required `from`, `to` as ISO dates; optional `orderStatus`, `paymentStatus`, `invoiceStatus`; `page` default 0 (0–10000); `size` default 50 (1–100). Date interval must be valid and at most six months. Invoice filter supports `NOT_INVOICED`, `ISSUED`, `PARTIALLY_PAID`, `PAID`, `VOID`.

**Response:** object with `items` (list of row maps), `total`, `page`, `size`. Item fields include legacy order totals, snapshot fields when present, commission net, seller platform charges and invoice ID/status. The endpoint is a read-only reconciliation query.

### GET /admin/seller-financial-reconciliation/sellers/{sellerId}/summary and /issues

**Auth:** ADMIN. Both require `from` and `to` ISO dates and use the same maximum six-month range as the order list. Optional `orderStatus`, `paymentStatus` and `invoiceStatus` filters are applied consistently to the summary, issue list and order list. Summary aggregates the entire filtered selection, not only the current page. Issue rows are read-only and identify missing snapshots, unconfigured tax, unconfigured commission basis and order-total mismatches. The issue endpoint returns at most 500 rows; it never repairs or backfills financial records.

### GET /admin/seller-financial-reconciliation/sellers/{sellerId}/orders/{orderId}

**Auth:** ADMIN. **Response:** object containing `snapshot`, `components`, `commissionLedger`, `sellerCharges`. A missing snapshot returns 404. Snapshot component rows expose the selected columns in the controller query; ledger and charge rows are ordered by creation time/ID.

### GET /admin/seller-billing/sellers/{sellerId}/invoices/preview and POST the same path

**Auth:** ADMIN. Required query `periodStart` as ISO date. Preview is read-only; POST calls the idempotent seller-month statement issuance service. The exact nested response fields are defined by `SellerBillingInvoiceService`; inspect that service before hard-coding a client DTO.

### Admin financial configuration

**Auth:** ADMIN. GET returns the latest tax rules, buyer platform fee rules, seller platform fee rules, KU legal/tax profiles, delivery classifications and configuration audit entries. POST endpoints create a new draft with server-derived actor metadata; clients cannot set approval or activation fields. The decision endpoint supports `SELLER_PLATFORM_FEE` in addition to the other configuration types and accepts `FinancialRuleApprovalRequest` (`decision`, `reason`, `evidenceReference`) and records an audit entry. Seller tax-profile versions are retained separately from the legacy current-profile projection. An approval leaves `ACTIVE=0`; there is no activation action in this PR. TIERED buyer fee models and delivery supplier model `SELLER_SUPPLIED` are rejected because the current persisted schema does not support them safely.

**POST /admin/seller-billing/invoices/{invoiceId}/debit-notes**

**Auth:** ADMIN. Body: `amount` (positive INR with at most two decimal places), `reason` (required, max 500), `idempotencyKey` (required, 16–100 characters). Creates an append-only commercial adjustment linked to the original statement; it does not mutate the issued invoice amount or assess tax. Reusing the key with identical details returns the prior note; different details return 409. Original statement PDF remains classified as a commercial statement.

### GET /admin/seller-billing/invoices/{invoiceId}/pdf

**Auth:** ADMIN. No body. Returns PDF bytes with `Content-Type: application/pdf`, attachment filename based on invoice ID and `Cache-Control: no-store`. Missing invoice returns 404. It is a commercial statement, not a GST/tax invoice.

### GET /admin/seller-billing/invoices/{invoiceId}/email-status

**Auth:** ADMIN. Response contains invoice ID and outbox state; when no event exists returns `NOT_QUEUED`, `deliveryEnabled=false`, `sent=false`. Existing event response includes outbox columns, `deliveryEnabled=false`, computed `sent`, and a notice that no provider worker is configured. PENDING is not delivery.

### GET /admin/seller-financial-reports/summary

**Auth:** ADMIN. Required `from`, `to` dates; source service enforces a maximum twelve-month range. Read-only snapshot-backed report. Exact response fields are defined by `SellerFinancialReportService`; see the service and tests before building a strongly typed external client.

### POST /admin/seller-billing/invoices/{invoiceId}/credit-notes

**Auth:** ADMIN. The controller enforces ROLE_ADMIN and delegates the idempotent, transactional credit-note operation to SellerBillingCreditNoteService. Current documented command fields are `amount`, `reason`, `idempotencyKey`; key length 16–100. Reusing the same key and same command returns the existing credit note; reusing it with changed amount/reason is rejected. Prepaid restoration is append-only and idempotent. Exact response keys are service-defined.

### POST /admin/orders/{orderId}/refunds

**Auth:** ADMIN. Request requires `amount`, `reason`, `commissionRefundBasis`. The basis is product-only (excludes GST and delivery); send explicit zero for delivery/other-only refunds. Server rejects negative/missing basis, basis above refund amount, cumulative basis above captured commission basis and ambiguous historical refund basis. Refund workflows are mutually guarded against overlapping seller/admin refunds. V68 adds nullable historical basis; NULL means unknown, not zero. Provider settlement is not independently verified by this endpoint.

### GET /privacy/notice-metadata

**Auth:** public. Returns the configured notice `version`, `privacyContact`, `grievanceContact` and `publicationStatus`. Defaults are version `2026-11-16-v1`, contacts `NOT_CONFIGURED` and publication status `DRAFT_CONTACTS_REQUIRE_CONFIGURATION`.

### POST /me/privacy/notice-acknowledgement

**Auth:** authenticated account. The controller derives userId from the session. Body fields: required `version`, optional `language` (default `en`; accepted `en`, `hi`, `pa`). The service performs an idempotent MERGE keyed by user/version/language and writes a security audit event. Response: `success`, `version`, `acknowledged`.

### POST /me/privacy/requests and GET /me/privacy/requests

**Auth:** authenticated account. The controller derives userId from the session; callers cannot select another account. POST body fields: required `type` in `ACCESS`, `CORRECTION`, `ERASURE`, `WITHDRAW_CONSENT`, `GRIEVANCE`; optional `details` max 2,000 chars. Response is HTTP 201 with `success`, `requestId`, `status=OPEN`, `requestedAt`; due date is set to 30 days and creation is audited transactionally. GET returns only the current user's own requests, newest first.

### GET /admin/privacy/requests and PUT /admin/privacy/requests/{id}

**Auth:** ADMIN plus the existing admin step-up requirement. GET accepts optional `status` (default `OPEN`; allowed OPEN/IN_REVIEW/COMPLETED/REJECTED) and returns the oldest-first review queue. PUT body accepts `status` and optional `resolutionNote`; closing as COMPLETED or REJECTED requires a nonblank note (max 2,000 chars). Missing request returns 404. Updates and actor audit are transactional; actor userId is derived from the authenticated admin session.

### GET/PUT /admin/compliance/requirements

**Auth:** ADMIN plus the existing admin step-up requirement. GET returns the compliance configuration map. PUT accepts nonblank string values (max 2,000 chars) for the service allow-list: `SELLER_GST_REQUIRED`, `SELLER_FSSAI_REQUIRED_CATEGORIES`, `SELLER_GST_REQUIRED_CATEGORIES`, `MINIMUM_REGISTRATION_AGE`, `ALLOW_MINOR_REGISTRATION`, `PRIVACY_NOTICE_VERSION`, `PRIVACY_CONTACT_EMAIL`, `GRIEVANCE_CONTACT_EMAIL`, `SELLER_BILL_MALWARE_SCAN_ENABLED`, `SELLER_REGISTRATION_DOC_MALWARE_SCAN_ENABLED`. Boolean settings require true/false; minimum age is 18–100; enabling `ALLOW_MINOR_REGISTRATION=true` is rejected until parental-consent and child-data safeguards exist. Changes are audited transactionally and return `success`, `settings`.

## DTO coverage status

The source tree contains 49 DTO Java files across the `dto/{address,admin,api,auth,dailyhelp,delivery,financial,order,product,seller}` packages. The typed DTO field catalogue below lists all 49 source DTO types and their record components. Validation constraints are recorded only where visible in the source annotations; unannotated fields do not acquire validation rules by implication. Controller binding/response mapping must still be confirmed before treating a DTO as a particular operation's wire contract. Map/JDBC response contracts remain dynamic and are documented from the controller/service SQL-selected keys and method bodies.

## Source files to inspect for each contract

- Controllers: `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/controller`
- DTOs: `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/dto`
- Security: `config/SecurityConfig.java`, `config/SessionAuthenticationFilter.java`, `security/AdminMfaFilter.java`, `security/OtpAbuseProtectionFilter.java`
- Services: `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service`
- Frontend clients: `src/services/domains`, `src/services/http`, `src/services/apiTypes.ts`
- Tests: `backend-java-spring/src/test`, `tests`, `e2e` and workflow definitions.

## Change checklist

For every API change, update: controller mapping, DTO validation, service authorization/ownership, response serialization, error mapping, frontend domain client/types, backend unit/integration tests, browser E2E where user-visible, this reference and [Database reference](DATABASE.md) when persistence changes. Record exact commit and test evidence; do not infer deployed behavior from source or CI alone.

## Typed DTO field catalogue (verified source records)

The following record components and visible Jakarta validation annotations were read from the named DTO source files on this baseline. This is a source-level DTO catalogue; confirm that a controller binds/returns a DTO before treating it as that endpoint's wire contract. Unannotated fields do not acquire validation rules by implication.

### Identity and address
- SendOtpRequest: identifier (required nonblank), type, mode.
- VerifyOtpRequest: identifier, otp, type, mode, name, role, locality, address, addressLine1, landmark, formattedAddress, placeId, latitude, longitude, email (email format), phone (10 digits), emailOtp, phoneOtp, leadId, storeName, category, vehicleType, vehicleNumber, licenseNumber, businessType, registeredBusinessName, shopNumber, wardNumber, streetLocality, pinCode, gstNumber, fssaiNumber, fssaiLicenseType, fssaiExpiryDate, openingTime, closingTime, weeklyClosedDay, preparationMinutes, agreementAccepted, agreementVersion.
- ProfileUpdateRequest: name (max 150), phone (10 digits), locality (max 150), address (max 500), addressLine1 (max 300), landmark (max 200), formattedAddress (max 500), placeId (max 255), latitude, longitude.
- AddressRequest: label (max 50), addressLine1 (required, max 300), landmark (max 200), formattedAddress (max 500), placeId (max 255), latitude, longitude, isDefault.
- AddressResponse: addressId, label, addressLine1, landmark, formattedAddress, placeId, latitude, longitude, isDefault, createdAt, updatedAt.
- UserResponse: userId, email, phone, name, role, locality, address, addressLine1, landmark, formattedAddress, placeId, latitude, longitude, isVerified, isAdmin, avatarUrl, addresses.
- ErrorResponse: success, message, code, timestamp.

### Orders and products
- PlaceOrderRequest: buyerName (required, max 150), buyerPhone (required, 10 digits), buyerEmail (email), deliveryAddress (required, max 500), deliveryLocality (required, max 150), sellerId (required), subtotal (required >=0), discountAmount (>=0), deliveryFee (>=0), finalPayable (required >=0), paymentMethod (required), distanceKm (>=0), deliveryLatitude (-90..90), deliveryLongitude (-180..180), deliveryPlaceId (max 255), items (required non-empty nested list).
- OrderItemRequest: productId (required), quantity (required positive integer), negotiatedPrice, acceptedOfferId.
- MultiSellerCheckoutRequest: deliveryAddress (required, max 500), deliveryLocality (required, max 150), paymentMethod (required), fulfilmentMode (DELIVERY or STORE_PICKUP), distanceKm (>=0), deliveryLatitude (-90..90), deliveryLongitude (-180..180), deliveryPlaceId (max 255), items (required non-empty nested list). The source comment states seller and price data are resolved by the server.
- OrderItemResponse: itemId, productId, title, quantity, unitPrice, negotiatedPrice, totalPrice.
- OrderResponse: orderId, buyerName, buyerPhone, buyerEmail, deliveryAddress, deliveryLocality, deliveryLatitude, deliveryLongitude, deliveryPlaceId, sellerId, sellerName, sellerAddress, sellerLocality, checkoutGroupId, fulfilmentStatus, fulfilmentMode, subtotal, billDiscountAmount, couponDiscountAmount, couponCode, deliveryFee, isFreeDelivery, totalAmount, paymentMethod, paymentStatus, status, deliveryAgentId, distanceKm, estimatedDeliveryMins, placedAt, updatedAt, items.
- OrderPlacementResponse: order, deliveryOtp. Delivery checkouts return an empty deliveryOtp at placement; the authenticated buyer receives the delivery OTP from live tracking only at PICKED_UP or OUT_FOR_DELIVERY. STORE_PICKUP retains its separate pickup confirmation OTP contract. Clients must not log OTP values.
- MultiSellerOrderPlacementResponse: checkoutGroupId, orders.
- ProductResponse: productId, sellerId, nested seller summary (sellerId, name, locality, distanceKm, rating, baseDeliveryFee, minOrderForFreeDelivery), title, category, description, imageUrl, mrp, sellerPrice, additionalDiscountPercent, effectivePrice, stock, unit, tags, isFeatured.
- SellerProductRequest: title (required), category (required), description, imageUrl, mrp (required >=0.01), sellerPrice (required >=0.01), additionalDiscountPercent (>=0), stock (>=0), unit, tags, isFeatured.
- SellerDiscountRequest: minBillAmount (required >=0), discountPercentage (>=0), flatDiscount (>=0), description (required).

### Delivery
- DeliveryRegistrationRequest: fullName (required, max 150), phone (required, max 30), email (required email, max 255), avatarUrl (max 500), vehicleType (required), vehicleNumber (required, max 50), licenseNumber (required, max 50), currentLocality (required, max 150).
- AvailableDeliveryJobResponse: orderId, deliveryLocality, sellerName, sellerAddress, sellerLocality, checkoutGroupId, fulfilmentStatus, fulfilmentMode, status, distanceKm, estimatedDeliveryMins, placedAt. Source explicitly withholds buyer contact/address/location until assignment.
- DeliveryJobResponse: orderId, buyerName, buyerPhone, deliveryAddress, deliveryLocality, deliveryLatitude, deliveryLongitude, sellerName, sellerAddress, sellerLocality, checkoutGroupId, fulfilmentStatus, fulfilmentMode, status, deliveryAgentId, distanceKm, estimatedDeliveryMins, placedAt, updatedAt, items (productId, title, quantity). Source explicitly excludes buyer email, payment/coupon details, discounts, internal place IDs, delivery OTP and payout snapshots.

### Daily Help
- DailyHelpBookingRequest: serviceId (required), buyerName (required), buyerPhone (required), address (required), locality, scheduledStart (required LocalDateTime), requestedHours (required 1.0–12.0), slotId (required).
- DailyHelpStartRequest: professionalId and otp (both required).
- DailyHelpCompleteRequest: professionalId (required), otp (max 10), overrideReason (max 1000).
- DailyHelpStatusRequest: professionalId and status (both required).
- DailyHelpSlotRequest: slotDate, startTime, endTime (all required).
- DailyHelpProfessionalRegistrationRequest: name, phone, locality, wardNumber (all required).
- DailyHelpProfessionalAvailabilityRequest: status (required), locality.
- DailyHelpServiceAdminRequest: category (required), name (required), description, pricingUnit (required), pricePerHour (required >=0.01), minHours (required >=1), imageUrl, active (required).
- DailyHelpBookingResponse: id, serviceId, serviceName, buyerName, buyerPhone, address, locality, scheduledStart, requestedHours, hourlyRate, estimatedTotal, status, professionalId, professionalName, professionalPhone, startOtp, otpVerifiedAt, serviceStartedAt, serviceCompletedAt, completionOtp, completionOverrideReason, completionOverrideAt. OTPs are included only when mapper argument exposeOtp=true; completion OTP only for IN_PROGRESS.
- DailyHelpProfessionalResponse: professionalId, userId, fullName, phone, rating, reviewCount, currentLocality, status, verified, registeredAt, updatedAt.
- DailyHelpProfessionalEarningsResponse: today, lifetime, completedBookings.
- DailyHelpProfessionalDashboardResponse: professional, earnings, jobs.
- DailyHelpServiceResponse: id, category, name, description, pricingUnit, pricePerHour, minHours, imageUrl, active.
- DailyHelpServiceAdminResponse: id, category, name, description, pricingUnit, pricePerHour, minHours, imageUrl, active, createdAt, updatedAt.
- DailyHelpSlotResponse: slotId, professionalId, professionalName, locality, slotDate, startTime, endTime, status, bookingId, rating.

### Financial configuration DTOs (draft-only)
These models do not mean a tax/fee rule is approved, active or applied to checkout. Actor/approval fields remain server-controlled.
- TaxRuleDraftRequest: taxCategoryCode (required, max 40), chargeCode, supplyType, taxApplicability, taxRate (0–100, four decimal places), priceMode, jurisdictionMode, taxComponentSplit, classificationCode (max 40), effectiveFrom, effectiveTo, changeReason (required, max 500), evidenceReference (required, max 500).
- KuLegalTaxProfileDraftRequest: legalEntityName (required, max 180), registrationStatus, gstin (max 15), registeredAddress (max 500), stateCode (max 2), invoiceSeriesPrefix (max 24), commission/buyer-platform-fee/seller-platform-fee/delivery SAC codes (max 20 each), eInvoiceAssessment, eWayBillAssessment, effectiveFrom, effectiveTo, changeReason and evidenceReference (required, max 500 each).
- AdminSellerTaxProfileDraftRequest: sellerId (required, max 64; server-controlled actor remains separate), taxRegime (required enum), gstin (max 15), legalName (max 180), registeredAddress (max 500), stateCode (max 2), placeOfSupply (max 80), effectiveFrom (required), effectiveTo, changeReason (required, max 500), evidenceReference (required, max 500). This is an admin-authored draft; it never activates tax treatment.
- SellerTaxProfileDraftRequest: taxRegime, gstin (max 15), legalName (max 180), registeredAddress (max 500), stateCode (max 2), placeOfSupply (max 80), effectiveFrom, effectiveTo, changeReason and evidenceReference (required, max 500 each). Seller identity is principal-derived.
- BuyerPlatformFeeRuleDraftRequest: scope, scopeReference (max 80), feeModel, feeValue (>=0, three decimal places), tiers, basis, taxCategoryCode (max 40), effectiveFrom, effectiveTo, changeReason and evidenceReference (required, max 500 each). Nested FeeTierDraft: minimumBasis (required >=0), maximumBasis (>=0), feeModel, feeValue (required >=0).
- DeliveryFinancialClassificationDraftRequest: supplierModel, collector, beneficiary, revenueRecognition, deliveryPriceMode, supplierReference (max 100), serviceTaxCategoryCode (max 40), serviceClassificationCode (max 20), effectiveFrom, effectiveTo, changeReason and evidenceReference (required, max 500).
- FinancialRuleApprovalRequest: decision, reason (required, max 500), evidenceReference (required, max 500); approver identity is principal-derived.
- FinancialComponentResponse: componentKey, componentType, chargeCode, owner, payer, supplierModel, collector, beneficiary, sourceType, sourceId, taxCategoryCode, classificationCode, taxApplicability, taxComponent, basisAmount, rate, taxAmount, signedAmount, ruleId, ruleStatus, displayOrder. Source says draft normalized read shape; no endpoint wired in G1.
- FinancialConfigurationStatusResponse: configurationId, configurationType, status, enabled, createdBy, createdAt, changeReason, evidenceReference, approvedBy, approvedAt, effectiveFrom, effectiveTo. Sensitive tax identity fields intentionally omitted.

### DTO contract maintenance
For every controller-bound DTO, include source path and all record fields. Map/JDBC results require the SQL-selected keys and null behavior. Record-component or validation changes require same-PR API documentation and tests.

## Additional controller routes verified from source

**AdminSellerOnboardingController** (base /admin/seller-leads; ROLE_ADMIN through /admin matcher):
- GET /admin/seller-leads (optional status, search; page default 0, size 25, dueOnly false)
- GET /admin/seller-leads/assignees
- GET /admin/seller-leads/summary
- GET /admin/seller-leads/{leadId}/activity
- POST /admin/seller-leads/{leadId}/resend-contact-otps
- PATCH /admin/seller-leads/{leadId} (Map body keys assignedTo, status, followUpAt, outcome)
- GET /admin/seller-leads/{leadId}/notes
- POST /admin/seller-leads/{leadId}/notes (Map keys note, outcome, followUpAt)

All seller-lead CRM routes above require ROLE_ADMIN and a fresh AdminMfaFilter step-up. SellerOnboardingLeadService owns the lead queries, status transitions, OTP resend, notes and audit persistence. The directory clamps page to >=0 and size to 1–100; assignees are restricted to active admin users; activity combines bounded lead/application audit histories. Resend is allowed only while the lead remains STARTED. PATCH accepts assignedTo/status/followUpAt/outcome, validates the lead transition graph and active-admin assignee, parses ISO local date-time and records the authenticated admin userId as actor (any body actor is ignored). Notes are lead-scoped; note text is required and limited to 2000 characters, and note/audit writes share a transaction.


**AdminSellerPaymentController** (base /admin/payment-destinations):
- GET /admin/payment-destinations (optional status)
- GET /admin/payment-destinations/order-issues (optional status)
- PATCH /admin/payment-destinations/order-issues/{issueId} (body status)
- GET /admin/payment-destinations/complaint-suspension-policy
- GET /admin/payment-destinations/complaint-suspension-policy/history
- PUT /admin/payment-destinations/complaint-suspension-policy (body threshold)
- GET /admin/payment-destinations/cod-settings
- PUT /admin/payment-destinations/{sellerId}/cod (body enabled)
- PUT /admin/payment-destinations/{sellerId}/activation (body active)
- POST /admin/payment-destinations/{sellerId}/review (body approve, activate, reason)

**SellerPaymentController** (base /sellers/me; every route resolves the seller from an explicit Bearer token and active SELLER session):
- GET/PUT `/sellers/me/payment-destination` (PUT body upiId, payeeName)
- GET `/sellers/me/complaints`
- GET `/sellers/me/complaints/summary`
- POST `/sellers/me/complaints/{issueId}/response` (body response)
- GET `/sellers/me/payments`
- POST `/sellers/me/payments/{paymentId}/decision` (required JSON Boolean `confirm`, required string `submissionRevision`, `reason` required for rejection)
- POST `/sellers/me/payments/{paymentId}/refund` (body action, reference, reason)

Seller UPI destination reads and writes are scoped to the seller profile resolved from the bearer session. Only APPROVED sellers can submit a UPI ID matching the service's UPI pattern and a payee name up to 150 characters. Submission always resets verification to PENDING_VERIFICATION and ACTIVE=false; an administrator must separately verify and activate it before buyers can pay that seller by UPI.

Complaint list and summary are scoped through the seller's orders. Seller responses must be nonblank and <=1,000 characters; the issue must belong to the seller and not be RESOLVED/CLOSED. A response moves the complaint to IN_REVIEW and appends an audit row. Complaint summary exposes unresolved count, configured suspension threshold and seller suspension state.

**Pending seller decision contract · coordinated release required (ST-15)**

GET `/sellers/me/payments` returns a non-cacheable seller-scoped list. Only a pending row with consistent submission evidence has a usable `submissionRevision`. Submit that exact opaque value with the decision for the displayed reference. Never reconstruct it from a browser timestamp, substitute the latest value for a stale selection, or log it. It is a concurrency check, not authorization. The server continues to enforce active seller session and ownership.

- Missing or malformed revision (64 lowercase hexadecimal characters required), non-Boolean or missing confirmation, or missing rejection reason returns 400. An unknown or foreign payment returns 404 for a well-formed request.
- Nonpending, replayed, stale or unverifiable decisions return 409. Refresh the list and require a fresh human review. Do not automatically retry. A current but expired submission retains the existing 410 handling.
- The list reads the generation and payment fields in one statement. The decision locks the seller-owned payment, then reads the generation again before expiry handling or writes. The revision binds seller, payment, order, normalized reference, currency, exact minor units and submission generation. The timestamp must exist but is never parsed by the browser for this check.
- If the feed or revision is unavailable, disable decisions and distinguish unverified status from a verified empty list. Keep unrelated COD collection available. Orders and Payments share the same decision state in the local integration. After a failed or uncertain write, the client requests GET only and never resubmits automatically. The existing server GET can still expire overdue payments. A replacement revision requires a new deliberate decision even if the reference and submission time look identical. Existing seller-owned payment/refund resolution retains the active role and ownership checks regardless of store approval; ordinary order fulfilment still requires approval.

The seller payment list runs the distributed-safe pending-payment expiry sweep, then reads only rows for the resolved seller. Payment decisions lock by paymentId+sellerId and only accept AWAITING_SELLER_CONFIRMATION; rejection requires a reason, expired submissions return 410, confirmation updates the order to PAID, and late confirmation after delivery accrues commission. Refund actions lock the seller-owned payment and allow INITIATE only from REQUESTED, COMPLETE only from INITIATED_BY_SELLER with an actual reference (6–100 alphanumeric/hyphen characters), and REJECT only from REQUESTED. A seller-caused cancellation after rider pickup forces a full refund and cannot be rejected. The workflow never treats a UPI app return or a submitted UTR as payment confirmation and never marks an external refund complete without a reference.

**SellerReturnController**
- POST /buyers/orders/{orderId}/returns (buyer role; body itemId, quantity, reason)
- GET /buyers/orders/{orderId}/return-eligibility (buyer role)
- GET /buyers/me/returns (buyer role)
- GET /sellers/me/returns (seller bearer)
- POST /sellers/me/returns/{returnId}/decision (body approve, reason)
- POST /sellers/me/returns/{returnId}/receipt (body acceptedQuantity, condition, note)
- POST /sellers/me/returns/{returnId}/refund (body action, method, reference)
- GET /delivery/returns/available and GET /delivery/returns/mine (delivery role)
- POST /delivery/returns/{returnId}/claim
- POST /delivery/returns/{returnId}/pickup (body reference)
- POST /delivery/returns/{returnId}/handover (body reference)

Buyer return request/eligibility/history routes require an active BUYER session and derive buyer identity from the authenticated principal. Seller decision/receipt/refund/history routes require a bearer session resolved to the current seller profile and scope every return by sellerId. Seller `approve` must be an explicit Boolean; missing or invalid values return 400 rather than defaulting to rejection. Delivery return pickup routes require an active DELIVERY session, derive the rider profile from the principal and enforce assigned-rider ownership, status transitions and replay guards. Return windows, category policy, remaining quantity and refund conflict checks are service enforced and audited.

**E2E-only controllers** (not customer APIs; staging configuration, allow-list, strong tokens and run-scoping are mandatory):
- E2eAuthController: POST /e2e/auth/token (headers X-E2E-Flow-Token, X-E2E-Run-Id; body identifier, role)
- E2eFixtureController: POST /e2e/fixtures/prepare/{runId}, /portal-handoff-expiry-cleanup/{runId}, /rate-limit-probe/{runId}; X-E2E-Flow-Token header
- E2eOtpController: GET /e2e/otp/ready and /latest (identifier query; X-E2E-OTP-Token header)
- E2eRunCleanupController: POST /e2e/cleanup/{runId} (X-E2E-Flow-Token header)
These operations can provision or delete synthetic data. Never call them against an unverified database or non-staging environment. The outer /e2e/** security matcher is not the complete protection; controller checks fail closed.

**Diagnostics — AdminDiagnosticsController**

| Verb | Path | Purpose |
|---|---|---|
| GET | `/admin/diagnostics` | Read-only database connectivity, current-admin account presence, allowlisted table counts and recent Flyway history |

The response contains `checkedAt`, `database` (`status`, `schema`), `identityCheck.currentAdminAccountPresent`, `tableCounts`, `tableCountErrors`, `migrations` (`historyStatus`, `latest`, `v13Status`) and `readOnly`. Database/table/history failures are reported as degraded or per-section status rather than failing the entire response. The route remains under the existing `/admin/**` security boundary.

When `KU_ADMIN_DATABASE_WORKSPACE_ENABLED=true` **and** `E2E_FLOW_AUTH_ENV=staging`, the same diagnostics route offers `databaseWorkspaceEnabled` to a verified root administrator. The optional `preset` selector accepts only `FIXTURE_PROFILES` (counts for the single configured allowlisted test identity), `TABLE_INVENTORY` (owned table names), `SCHEMA_SUMMARY` (owned schema object counts), or `TABLE_COLUMNS` (owned-table column metadata, requires a validated `table` parameter). The last query uses a bound parameter, not an interpolated SQL identifier. The response includes `queryResult` with a fixed column projection, at most 100 rows, a truncation marker and check time. Statements time out after eight seconds. Results exclude actual customer records, credentials, tokens, defaults and free-form SQL. Normal role/session verification and fresh session-bound admin MFA remain mandatory, plus explicit root allowlist enforcement. Each executed preset releases its read connection before independently writing a redacted audit event in an eight-second transaction; no result is returned if its audit write fails. The feature fails closed outside the designated staging environment; no arbitrary SQL, business mutation or DDL is supported.


### Additional admin DTOs
- AdminAnalyticsResponse: totalStores, approvedStores, totalProducts, totalOrders, totalGmv, totalBuyers, activeDeliveryAgents, categories (category, productCount, orderCount, revenue), localities (locality, sellerCount, productCount, orderCount).
- AdminBuyerResponse: userId, name, email, phone, locality, address, formattedAddress, isVerified, createdAt, lastLogin.
- AdminDeliveryAgentResponse: agentId, userId, fullName, phone, email, avatarUrl, vehicleType, vehicleNumber, licenseNumber, status, availableForJobs, rating, totalTrips, todayEarnings, totalEarnings, currentLocality, wardNumber, currentLatitude, currentLongitude, locationUpdatedAt, registeredAt.
- AdminSearchTrendResponse: query, searchCount.
- AdminSellerResponse: sellerId, userId, storeName, ownerName, email, phone, avatarUrl, category, address, locality, distanceKm, latitude, longitude, locationVerified, rating, reviewCount, status, storeOpen, gstNumber, fssaiNumber, minOrderForFreeDelivery, baseDeliveryFee, description, registeredAt, approvedAt, businessType, registeredBusinessName, shopNumber, wardNumber, streetLocality, pinCode, landmark, gstVerificationStatus, fssaiVerificationStatus, fssaiLicenseType, fssaiExpiryDate, openingTime, closingTime, weeklyClosedDay, preparationMinutes, agreementVersion, agreementAcceptedAt. Proxy IP and E2E run metadata are intentionally excluded by DTO comment.


---

## Source refresh and endpoint coverage (24 December 2026)

**Verified source baseline:** `main` `54f1759003ffefe81627e7da8193e73dbf3d4d7c`. The existing route inventory above is retained; this refresh records the additional/current domain endpoints and implementation boundaries found in the controller tree. Paths below are application-relative; prepend `/api/v1` where the runtime context path is enabled. Exact DTO fields, security matcher, validation and response shape must be read from the linked controller/service/DTO; this index intentionally does not invent JSON schemas.

### Buyer commerce, payments, tracking and returns

| Verb | Path | Controller / purpose |
|---|---|---|
| GET | `/buyers/delivery-estimate` | BuyerController: configured delivery estimate |
| GET | `/buyers/products/search` | BuyerController: product search |
| POST | `/buyers/orders` | BuyerController: single-seller order |
| POST | `/buyers/orders/checkout` | BuyerController: multi-seller checkout |
| POST | `/buyers/orders/{orderId}/cancel` | BuyerController: buyer cancellation |
| POST | `/buyers/orders/{orderId}/confirm-pickup` | BuyerController: buyer pickup confirmation |
| GET | `/buyers/me/orders` | BuyerController: buyer-owned order history |
| GET | `/buyers/orders/{orderId}/item-adjustments` | BuyerController: item adjustment batches |
| POST | `/buyers/order-adjustments/{batchId}/refund-destination` | BuyerController: refund destination capture |
| GET | `/buyers/orders/{orderId}/track` | BuyerController: order tracking |
| GET | `/buyers/orders/sellers/{sellerId}/payment-options` | BuyerPaymentController |
| GET | `/buyers/orders/checkout-groups/{checkoutGroupId}/payments` | BuyerPaymentController |
| GET | `/buyers/orders/{orderId}/payment` | BuyerPaymentController |
| POST | `/buyers/orders/{orderId}/payment/utr` | BuyerPaymentController: payment reference |
| POST | `/buyers/orders/{orderId}/payment/refund` | BuyerPaymentController: buyer refund request |
| GET | `/buyers/orders/issues` | BuyerPaymentController: issue list |
| POST | `/buyers/orders/{orderId}/issues` | BuyerPaymentController: report issue |
| GET | `/buyers/orders/{orderId}/return-eligibility` | SellerReturnController |
| POST | `/buyers/orders/{orderId}/returns` | SellerReturnController |
| GET | `/buyers/me/returns` | SellerReturnController |
| GET | `/tracking/orders/{orderId}` | DeliveryTrackingController |
| POST | `/tracking/delivery/{agentId}/location` | DeliveryTrackingController |

### Delivery and Daily Help

| Verb | Path | Controller / purpose |
|---|---|---|
| GET | `/delivery/me` | DeliveryController: current agent |
| PUT | `/delivery/me/availability` | DeliveryController |
| GET | `/delivery/jobs/available` | DeliveryController |
| GET | `/delivery/route` | DeliveryController: persisted active route |
| GET | `/delivery/jobs/mine` | DeliveryController |
| POST | `/delivery/jobs/{orderId}/claim` | DeliveryController |
| POST | `/delivery/jobs/checkout/{checkoutGroupId}/claim` | DeliveryController |
| POST | `/delivery/jobs/{orderId}/confirm-pickup` | DeliveryController |
| POST | `/delivery/jobs/{orderId}/resend-otp` | DeliveryController |
| POST | `/delivery/jobs/{orderId}/verify-otp` | DeliveryController |
| GET | `/daily-help/services` | DailyHelpController |
| GET | `/daily-help/availability` | DailyHelpController |
| POST | `/daily-help/bookings` | DailyHelpController |
| GET | `/daily-help/bookings` | DailyHelpController |
| GET | `/daily-help/bookings/latest` | DailyHelpController |
| GET | `/daily-help/bookings/{bookingId}` | DailyHelpController |
| POST | `/daily-help/bookings/{bookingId}/cancel` | DailyHelpController |
| POST | `/daily-help/bookings/{bookingId}/status` | DailyHelpController |
| POST | `/daily-help/bookings/{bookingId}/start` | DailyHelpController |
| POST | `/daily-help/bookings/{bookingId}/complete` | DailyHelpController |
| POST | `/daily-help/professionals/register` | DailyHelpController |
| GET | `/daily-help/professionals/by-phone/{phone}` | DailyHelpController |
| POST | `/daily-help/professionals/{professionalId}/availability` | DailyHelpController |
| GET/POST/DELETE | `/daily-help/professionals/{professionalId}/slots[/{slotId}]` | DailyHelpController |
| GET | `/daily-help/professionals/{professionalId}/jobs/available` | DailyHelpController |
| POST | `/daily-help/professionals/{professionalId}/jobs/{bookingId}/accept` | DailyHelpController |
| GET | `/daily-help/professionals/{professionalId}/jobs` | DailyHelpController |
| GET | `/daily-help/professionals/{professionalId}/earnings` | DailyHelpController |
| GET | `/delivery/returns/available`, `/delivery/returns/mine` | SellerReturnController |
| POST | `/delivery/returns/{returnId}/claim`, `/pickup`, `/handover` | SellerReturnController |

### Seller, onboarding, documents, purchase invoices and commercial records

| Verb | Path | Controller / purpose |
|---|---|---|
| GET | `/sellers/me` | SellerController |
| PUT | `/sellers/me/address`, `/availability` | SellerController |
| GET/POST | `/sellers/me/products` | SellerController |
| PUT/DELETE | `/sellers/me/products/{productId}` | SellerController |
| GET | `/sellers/me/orders`, `/order-adjustments` | SellerController |
| POST | `/sellers/me/orders/{orderId}/unavailable-items` | SellerController |
| POST | `/sellers/me/order-adjustments/{batchId}/refund/destination`, `/refund/start`, `/refund/complete`, `/refund/failed` | SellerController |
| POST | `/sellers/me/orders/{orderId}/status` | SellerController |
| GET/POST | `/sellers/me/discounts` | SellerController |
| DELETE | `/sellers/me/discounts/{ruleId}` | SellerController |
| GET/PUT/DELETE | `/sellers/me/draft` | SellerRegistrationDraftController |
| POST | `/seller-registration/leads` | SellerOnboardingLeadController |
| POST | `/seller-registration/leads/{leadId}/send-contact-otps`, `/verify-contact`, `/callback` | SellerOnboardingLeadController |
| POST | `/seller-applications/self` | SellerApplicationController |
| GET/PUT | `/seller-applications/{id}` | SellerApplicationController |
| POST | `/seller-applications/{id}/documents`, `/submit` | SellerApplicationController |
| GET | `/seller-applications/{id}/documents` | SellerApplicationController |
| GET/POST/PUT | `/admin/seller-applications[/{id}]` | SellerApplicationController |
| POST | `/admin/seller-applications/{id}/documents`, `/submit` | SellerApplicationController |
| PATCH | `/admin/seller-applications/{id}/status` | SellerApplicationController |
| GET | `/admin/seller-applications/{id}/audit` | SellerApplicationReviewController |
| PATCH | `/admin/seller-applications/{id}/assignment`, `/documents/{documentId}/review` | SellerApplicationReviewController |
| GET | `/admin/seller-applications/{id}/documents/{documentId}/download` | SellerApplicationReviewController |
| POST/GET | `/sellers/me/documents` | SellerDocumentController |
| GET | `/admin/sellers/{sellerId}/documents`, `/{documentId}` | SellerDocumentController |
| POST | `/admin/sellers/{sellerId}/documents/{documentId}/scan`, `/verification` | SellerDocumentController |
| POST | `/sellers/me/purchase-invoices` | SellerBusinessController: invoice upload |
  - Seller approval, MIME/signature/size validation, malware scan, SHA-256, prior draft replacement, OCR extraction and initial draft line persistence delegate to SellerPurchaseInvoiceIngestionService.
| GET | `/sellers/me/purchase-invoices`, `/{invoiceId}` | SellerBusinessController |
| POST | `/sellers/me/purchase-invoices/{invoiceId}/retry-ocr`, `/items`, `/items/{itemId}/skip`, `/post-to-inventory`, `/complete-review` | SellerBusinessController |
  - OCR retry state/line inserts delegate to SellerPurchaseInvoiceIngestionService; item review and inventory posting delegate to dedicated purchase-invoice services.
| PUT | `/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}` | SellerBusinessController |
| GET | `/sellers/me/commercial-terms`, `/subscription-invoices`, `/commission-ledger` | SellerBusinessController |
| GET/PUT | `/sellers/me/payment-destination` | SellerPaymentController |
| GET | `/sellers/me/complaints`, `/complaints/summary`, `/payments` | SellerPaymentController |
| POST | `/sellers/me/complaints/{issueId}/response`, `/payments/{paymentId}/decision`, `/payments/{paymentId}/refund` | SellerPaymentController |
| GET | `/sellers/me/billing`, `/billing/invoices`, `/billing/invoices/{invoiceId}`, `/billing/invoices/{invoiceId}/pdf` | SellerBillingController |
| POST | `/sellers/me/prepaid-topups` | SellerBillingController |
| POST | `/sellers/me/returns/{returnId}/decision`, `/receipt`, `/refund` | SellerReturnController |

### Admin, finance, privacy, diagnostics and test-only endpoints

| Verb | Path | Controller / purpose |
|---|---|---|
| GET | `/admin/buyers`, `/admin/sellers`, `/admin/delivery`, `/admin/sellers/pending`, `/admin/delivery/pending`, `/admin/daily-help/helpers` | AdminController |
| PATCH | `/admin/sellers/{sellerId}`, `/admin/buyers/{userId}` | AdminController |
| POST | `/admin/sellers/{sellerId}/approve`, `/reject`; `/admin/delivery/{agentId}/approve`, `/reject` | AdminController |
| POST | `/admin/daily-help/helpers/{professionalId}/verification`, `/availability` | AdminController |
| GET/PUT | `/admin/daily-help/configuration`, `/admin/delivery/configuration` | AdminController |
| GET/POST/PUT | `/admin/daily-help/services[/{serviceId}]` | AdminController |
| GET | `/admin/accounts`, `/admin/accounts/{userId}/audit` | AdminController |
| POST | `/admin/accounts/{userId}/status`, `/revoke-sessions` | AdminController |
| GET/PATCH/POST/PUT | `/admin/orders[/{orderId}]`, `/admin/orders/{orderId}/cancel`, `/items`, `/history`, `/notes`, `/refunds`, `/refunds/{refundId}/processed` | AdminOrderController |
| GET | `/admin/diagnostics` | AdminDiagnosticsController |
| GET | `/admin/financial-configuration` | AdminFinancialConfigurationController |
| POST | `/admin/financial-configuration/{configurationType}/{configurationId}/decision` | AdminFinancialConfigurationController |
| PUT | `/admin/sellers/{sellerId}/commercial-terms` | AdminSellerCommercialController |
| POST | `/admin/sellers/subscription-invoices/generate`, `/admin/sellers/{sellerId}/subscription-invoices/{invoiceId}/record-payment` | AdminSellerCommercialController |
| GET | `/admin/sellers/subscription-invoices` | AdminSellerCommercialController |
| GET | `/admin/seller-financial-reconciliation/sellers`, `/sellers/{sellerId}/orders`, `/summary`, `/issues`, `/orders/{orderId}` | AdminSellerFinancialReconciliationController |
| GET/POST | `/admin/seller-billing/sellers/{sellerId}/invoices/preview`, `/invoices` | AdminSellerFinancialReconciliationController |
| GET | `/admin/seller-financial-reports/summary` | AdminSellerFinancialReportsController |
| POST | `/admin/seller-billing/invoices/{invoiceId}/debit-notes` | AdminSellerBillingDebitNoteController |
| GET | `/admin/seller-billing/topups`, `/admin/seller-billing/topups/{topupId}/proofs[/{proofId}]` | Billing/top-up proof controllers |
| GET | `/admin/payment-destinations` | AdminSellerPaymentController |
| GET | `/admin/payment-destinations/order-issues`, `/complaint-suspension-policy`, `/complaint-suspension-policy/history`, `/cod-settings` | AdminSellerPaymentController |
| PATCH | `/admin/payment-destinations/order-issues/{issueId}` | AdminSellerPaymentController |
| PUT | `/admin/payment-destinations/complaint-suspension-policy`, `/{sellerId}/cod`, `/{sellerId}/activation` | AdminSellerPaymentController |
| POST | `/admin/payment-destinations/{sellerId}/review` | AdminSellerPaymentController |
| GET/PUT | `/seller-service-area` | SellerServiceAreaController |
| GET/PUT | `/admin/seller-registration/otp-settings` | SellerRegistrationOtpConfigController |
| GET | `/admin/seller-registration/otp-settings/history` | SellerRegistrationOtpConfigController |
| GET | `/admin/mfa/status` | AdminMfaController |
| POST | `/admin/mfa/enroll`, `/confirm`, `/verify` | AdminMfaController |
| GET/POST/PUT | `/privacy/notice-metadata`, `/me/privacy/notice-acknowledgement`, `/me/privacy/requests` | PrivacyComplianceController |
| GET/PUT | `/admin/privacy/requests`, `/admin/compliance/requirements` | PrivacyComplianceController |
| GET/POST | `/negotiations` | NegotiationChatController |
| GET | `/negotiations/notifications` | NegotiationChatController |
| POST | `/negotiations/notifications/{notificationId}/read`, `/negotiations/{chatId}/messages`, `/negotiations/{chatId}/offers/{offerId}/respond` | NegotiationChatController |
| GET | `/buyers/orders/{orderId}/financial-summary`, `/sellers/me/orders/{orderId}/financial-summary` | OrderFinancialReadController (read-only financial views) |
| POST | `/analytics/search` | SearchAnalyticsController |
| GET | `/health/live`, `/health`, `/health/ready` | HealthController |
| POST | `/e2e/auth/token`, `/e2e/fixtures/prepare/{runId}`, `/e2e/fixtures/portal-handoff-expiry-cleanup/{runId}`, `/e2e/fixtures/rate-limit-probe/{runId}`, `/e2e/cleanup/{runId}` | E2E-only; run-scoped guard |
| GET | `/e2e/otp/ready`, `/e2e/otp/latest` | E2E-only; shared-run guard |

### Additional billing completion and return routes

| Verb | Path | Controller / purpose |
|---|---|---|
| GET | `/sellers/me/billing/payment-instructions` | SellerBillingCompletionController |
| PUT | `/admin/seller-billing/payment-instructions` | Admin-managed seller payment instructions |
| POST | `/sellers/me/prepaid-topups/{topupId}/proof` | Seller top-up proof submission |
| POST | `/admin/seller-billing/topups/{topupId}/request-info` | Admin requests additional top-up information |
| POST | `/sellers/me/prepaid-topups/{topupId}/resubmit` | Seller resubmits top-up proof |
| POST | `/admin/seller-billing/sellers/{sellerId}/adjustments` | Admin seller billing adjustment |
| POST | `/admin/seller-billing/invoices/{invoiceId}/credit-notes` | Admin credit note |
| POST | `/admin/seller-billing/invoices/{invoiceId}/debit-notes` | Admin debit note |
| GET | `/admin/seller-billing/topups/{topupId}/proofs`, `/proofs/{proofId}` | Admin top-up proof review/download |
| GET | `/sellers/me/returns` | Seller return queue |
| POST | `/sellers/me/returns/{returnId}/decision`, `/receipt`, `/refund` | Seller return decision/receipt/refund |

The Admin financial-configuration controller exposes GET `/admin/financial-configuration`, POST `/admin/financial-configuration/seller-tax-profiles`, `/tax-rules`, `/buyer-platform-fee-rules`, `/ku-tax-profiles`, `/delivery-classifications`, and POST `/{configurationType}/{configurationId}/decision`. The payment-destination controller exposes GET `/admin/payment-destinations`, GET/PATCH complaint issue operations, GET/PUT complaint suspension policy, GET policy history/COD settings, PUT seller COD/activation, and POST seller review. The Delivery return queue paths are GET only; the mutations are POST claim/pickup/handover.

**Known contract nuance:** some paths above share a controller class but have distinct authorization/ownership logic. `GET /auth/csrf` is not a bearer-token substitute; cookie-authenticated browser mutations use the configured CSRF contract. Admin endpoints require the admin security chain and may have additional permission, audit or MFA checks. E2E paths are never product APIs. The two financial-summary routes are GET operations; no mutation route is implied.

### Frontend API ownership

The current web client is split into domain modules under `src/services/domains/`: `authApi`, `adminApi`, `buyerApi`, `buyerOrdersApi`, `buyerPaymentsApi`, `buyerReturnsApi`, `catalogApi`, `dailyHelpApi`, `dailyHelpProviderApi`, `deliveryApi`, `deliveryReturnsApi`, `negotiationChatApi`, `sellerApi`, `sellerOnboardingApi`, `sellerPaymentsApi`, `sellerPurchaseInvoiceApi`, `sellerReturnsApi` and `trackingApi`. Shared transport/configuration is in `src/services/http/apiConfig.ts` and `secureApiFetch.ts`; wire DTO aliases live in `src/services/apiTypes.ts`. The API client may retain compatibility mappers for legacy response shapes; do not remove them without tracing every portal/component consumer and the backend wire contract.


## Seller credit policy and acceptance enforcement (PR B)

All seller credit routes are under the configured `/api/v1` prefix.

| Method | Route | Authorization | Purpose |
|---|---|---|---|
| GET | `/admin/seller-credit/sellers/{sellerId}` | ADMIN | Read seller billing mode, prepaid balance, unbilled charges, unpaid invoices, exposure, overdue count and policy thresholds |
| PUT | `/admin/seller-credit/sellers/{sellerId}` | ADMIN | Configure PREPAID/POSTPAID, minimum prepaid balance, credit limit, due/grace days and an explicit manual acceptance pause |
| PUT | `/admin/seller-credit/enforcement` | ADMIN | Set global gate to OFF, WARN_ONLY or ENFORCE with mandatory reason/evidence |
| GET | `/sellers/me/credit-notices` | SELLER | Read persisted seller credit and top-up notices |
| POST | `/sellers/me/credit-notices/{noticeId}/read` | SELLER | Mark only the authenticated seller's notice as read |

The seller policy update body contains `billingMode`, `minimumPrepaidBalance`, `creditLimit`, `dueDays`, `graceDays`, `approvePostpaid`, `adminPaused`, `pauseReason`, `changeReason` and `evidenceReference`. POSTPAID is rejected unless the administrator explicitly sets `approvePostpaid=true`. All policy and global gate changes are appended to `SELLER_CREDIT_AUDIT`.

New sellers and sellers without a policy row resolve to PREPAID, ₹0 minimum balance, ₹0 credit limit, 7 due days, 3 grace days and not manually paused. The global gate is seeded WARN_ONLY. WARN_ONLY records notices but does not block. ENFORCE can block only the PLACED → ACCEPTED_BY_SELLER transition; it does not interrupt accepted orders or automatically pause a seller. A manual administrator pause is separately audited and blocks only new acceptances.

Admin policy assessment/update and global enforcement routes require ROLE_ADMIN through `/admin/**` plus the existing AdminMfaFilter session-bound step-up. Update actors are taken from the authenticated `UserEntity.userId`; malformed principals are rejected rather than recording `Authentication.getName()`. Policy changes require a change reason and evidence reference; money values are non-negative INR with at most two decimals, due days are 1–90 and grace days are 0–90. POSTPAID requires explicit approval, and manual pause requires a separate reason.

Seller notice routes require an active SELLER bearer session and resolve sellerId from the authenticated stable userId. The list is newest-first and capped at 100. Mark-read uses a composite `NOTICE_ID + SELLER_ID` update, is idempotent, and returns 404 for a foreign or missing notice.

Exposure:
- PREPAID: `max(0, unbilled seller charges - verified prepaid balance)`.
- POSTPAID: `max(0, unbilled seller charges + unpaid invoices - verified prepaid balance)`.
- POSTPAID acceptance is blocked when exposure exceeds the approved credit limit or an invoice remains unpaid beyond the configured grace period.

Invoice due dates use the seller's configured due-days value for newly issued commercial statements. Existing issued invoices are not rewritten. Seller-direct buyer payments remain unchanged.

## Admin seller commercial terms — write contract

**PUT** `/admin/sellers/{sellerId}/commercial-terms` is an authenticated administrator operation. The request body is:

```json
{
  "pricingModel": "COMMISSION | SUBSCRIPTION | HYBRID",
  "commissionRate": 2.0,
  "monthlyFee": 299.00,
  "effectiveFrom": "2026-12-01"
}
```

- `pricingModel` is case-insensitive and normalized to uppercase by the backend.
- `commissionRate` is required and must be between 0 and 100 inclusive.
- `monthlyFee` is required and cannot be negative. SUBSCRIPTION and HYBRID require a positive monthly fee; HYBRID also requires a positive commission rate.
- `effectiveFrom` is optional; when omitted, the backend uses the current date in the Asia/Kolkata time zone.
- The seller must exist. A missing seller returns 404; invalid terms return 400.
- Terms are upserted for the seller/effective-date pair. This operation does not collect money or alter buyer-to-seller payment behavior.

The controller delegates validation and persistence to `SellerCommercialTermsService`; HTTP authentication and request binding remain in `AdminSellerCommercialController`. This is a service-boundary refactor only: the route, method, payload fields and response shape are unchanged.

## Admin seller prepaid top-up proof endpoints

- **GET** `/admin/seller-billing/topups/{topupId}/proofs` — administrator-only metadata listing for uploaded payment proofs. The top-up must exist; file bytes are not returned by this endpoint.
- **GET** `/admin/seller-billing/topups/{topupId}/proofs/{proofId}` — administrator-only download. The proof is scoped to both the requested top-up and proof ID. Responses use the stored media type, a sanitized attachment filename, and `Cache-Control: no-store`.
- Persistence reads and stored-file extraction are owned by `SellerBillingProofService`; the controller retains the explicit `ROLE_ADMIN` check and HTTP response construction. Existing paths and response behavior are preserved.


## Admin seller application review

The administrator-only seller application review routes remain under `/admin/seller-applications`:

- **GET** `/{id}/audit` — verifies the application exists and returns its latest 200 audit events.
- **PATCH** `/{id}/assignment` — accepts `assignedTo` (active administrator user ID or null/blank to clear); invalid/inactive administrators receive 400.
- **PATCH** `/{id}/documents/{documentId}/review` — accepts `decision` (`VERIFIED` or `REJECTED`) and optional `reason`; rejection requires a nonblank reason of at most 1000 characters. Verification is allowed only after a CLEAN malware scan. Document lookup and update are scoped to both application and document IDs.
- **GET** `/{id}/documents/{documentId}/download` — returns the stored file only when its malware scan status is CLEAN; quarantined files return 409. The response retains attachment filename, media type and `X-Content-Type-Options: nosniff`.

Persistence and business validation are owned by `SellerApplicationReviewService`; assignment/document review and their audit records are transactional. The existing admin security boundary and wire contracts are unchanged.


## Seller document upload and review

The seller document routes remain unchanged:

- **POST** `/sellers/me/documents` — requires a bearer-authenticated active SELLER session and a seller profile. Multipart fields are `documentType` and `file`.
- **GET** `/sellers/me/documents` — returns metadata for only the seller linked to the authenticated session; file bytes are never included.
- **GET** `/admin/sellers/{sellerId}/documents` — administrator-only metadata listing.
- **GET** `/admin/sellers/{sellerId}/documents/{documentId}` — administrator-only download scoped to both seller and document IDs. Download is blocked until scanning is CLEAN, except NOT_SCANNED is allowed only when malware scanning is explicitly disabled. Responses retain attachment disposition, `Cache-Control: no-store, private` and `X-Content-Type-Options: nosniff`.
- **POST** `/admin/sellers/{sellerId}/documents/{documentId}/scan` — administrator-only rescan; clean documents are not rescanned.
- **POST** `/admin/sellers/{sellerId}/documents/{documentId}/verification` — administrator-only VERIFIED/REJECTED decision; requires a clean scan (or the explicit disabled-scanner exception); REJECTED requires a reason of 1–1000 characters.

Uploads accept only the existing six document types, PDF/JPEG/PNG MIME types with matching file signatures, and files from 1 byte through 5 MiB. A clean scan returns 201; an indeterminate, failed or infected scan remains quarantined and returns 202. The service owns validation, persistence, scanner configuration, scan state transitions, seller-scoped repository reads and verification updates. The controller retains session/role checks and HTTP response construction. Existing route, payload and response contracts are preserved.


### C2-006 implementation note — reconciliation read service

Seller search, seller-scoped order financial detail, and invoice notice outbox status are implemented by `SellerFinancialReconciliationReadService`. The routes and response contracts above are unchanged. The order detail service enforces the seller/order pair in the snapshot lookup before loading financial component and ledger children. Invoice notice status remains explicitly non-delivery while no provider worker is configured.


### Admin seller financial reconciliation — paginated order read

The administrator-only **GET** `/admin/seller-financial-reconciliation/sellers/{sellerId}/orders` route retains its existing query contract: required `from` and `to` dates; optional `orderStatus`, `paymentStatus`, and `invoiceStatus`; `page` defaults to 0 and is limited to 0–10000; `size` defaults to 50 and is limited to 1–100. Date ranges are limited to six months. The response retains `items`, `total`, `page`, and `size`. The count and paginated row queries are parameterized, seller-scoped and read-only. Invoice filters support `NOT_INVOICED`, `ISSUED`, `PARTIALLY_PAID`, `PAID`, and `VOID`; other values return 400. The query remains snapshot-based and does not mutate or reconstruct financial records.

The controller retains ADMIN authorization, date/page validation and HTTP binding; query construction and JDBC reads are delegated to `SellerFinancialReconciliationReadService`.


## Privacy and compliance service boundary

The privacy and compliance routes retain their existing paths and wire contracts:

- **GET** `/privacy/notice-metadata` is public and returns `version`, `privacyContact`, `grievanceContact` and `publicationStatus`, using the existing defaults when configuration values are absent.
- **POST** `/me/privacy/notice-acknowledgement` requires an authenticated user. Body: `version` (required) and `language` (optional; defaults to `en`; supported values `en`, `hi`, `pa`). The response retains `success`, `version` and `acknowledged`. The user/version/language MERGE remains idempotent.
- **POST** `/me/privacy/requests` requires an authenticated user and returns 201. Body: `type` in `ACCESS`, `CORRECTION`, `ERASURE`, `WITHDRAW_CONSENT`, `GRIEVANCE`; optional `details` is limited to 2000 characters. New requests remain `OPEN`, due 30 days after creation, and the response retains `success`, `requestId`, `status`, `requestedAt`.
- **GET** `/me/privacy/requests` requires an authenticated user and returns only that user's requests, newest first, with the existing request, status, timestamp and resolution fields.
- **GET** `/admin/privacy/requests` requires ADMIN; `status` defaults to `OPEN` and supports `OPEN`, `IN_REVIEW`, `COMPLETED`, `REJECTED`.
- **PUT** `/admin/privacy/requests/{id}` requires ADMIN. Status must be in the same set; closing as `COMPLETED` or `REJECTED` requires a nonblank `resolutionNote`; notes are limited to 2000 characters. Missing request remains 404. Existing status-update behavior is retained; no additional transition rules are imposed.
- **GET/PUT** `/admin/compliance/requirements` require ADMIN. Updates retain the existing setting allow-list, nonblank/2000-character checks, boolean validation, minimum age 18–100 and rejection of enabling minor registration.

`PrivacyComplianceService` owns JDBC operations and validation. The controller retains authentication principal extraction and administrator authorization. Notice acknowledgement, request creation, request status updates and compliance configuration updates now commit their audit event in the same transaction as the corresponding data change. No route, schema, migration or frontend caller changes are part of this service-boundary refactor.


## Admin return policies

The root-administrator-only **GET** `/admin/returns/policies` route lists configured policies ordered by category. **PUT** `/admin/returns/policies` creates or updates one policy with `category`, Boolean `returnable`, and whole-number `returnWindowDays`. Categories are uppercased and limited to 100 characters; accepted values are `*`, the existing alphanumeric category pattern, or `PRODUCT:[A-Z0-9_-]+`. Return windows are 1–90 days for returnable categories and 0–90 days when disabled. Each write records previous and new values plus the root administrator in the append-only `KU_RETURN_POLICY_EVENTS` audit table in the same transaction. The controller retains the root-admin authorization check; `ReturnPolicyService` owns validation and persistence. Routes and response fields are unchanged.


## Admin Daily Help booking configuration

The administrator configuration routes retain their existing contract:

- **GET** `/admin/daily-help/configuration` returns `turnaroundBufferMinutes`; a stored null value continues to default to 15.
- **PUT** `/admin/daily-help/configuration` accepts `turnaroundBufferMinutes` as a JSON number from 0 through 120 inclusive. Non-numeric and out-of-range values return 400; fractional values continue to require an exact whole-number conversion.
- The update changes only `DAILY_HELP_TURNAROUND_MINUTES` in `KU_COMPLIANCE_CONFIG`, then returns the same response shape as the GET route.

`DailyHelpConfigurationService` owns the JDBC read, validation and update transaction. The controller retains route binding and the existing admin security boundary. The setting continues to be consumed by Daily Help booking availability checks; no booking lifecycle, provider, schema, migration or frontend contract is changed.


## Admin Daily Help helper and service catalogue administration

The admin helper directory and helper mutations remain under `/admin/**` and therefore require ROLE_ADMIN. The directory returns the existing professional response projection. Verification accepts the `verified` Boolean query parameter; revoking verification also forces the professional OFFLINE. Availability accepts AVAILABLE, OFFLINE or UNAVAILABLE (case-insensitive, surrounding whitespace allowed; UNAVAILABLE remains supported for the mobile provider client) and an optional locality of at most 150 characters; setting AVAILABLE requires the helper to be verified.

The admin service catalogue routes remain GET/POST `/admin/daily-help/services` and PUT `/admin/daily-help/services/{serviceId}`. Requests retain category, name, description, pricingUnit, pricePerHour, minHours, imageUrl and active fields. Validation now matches DAILY_HELP_SERVICES storage bounds: category 100, name 150, description 1000, pricingUnit 20, pricePerHour >= 0.01 with precision 10,2, minHours >= 1, imageUrl 500 and active 0/1. The service continues to normalize category/name/description, uppercase pricingUnit, generate IDs and timestamps, and return the same DailyHelpServiceAdminResponse projection.

DailyHelpService owns catalogue reads and mutations; the existing admin API hooks, dashboard refresh, helper/service tabs and action workflows remain the callers. No routes or schema were changed.


Admin payment-destination and complaint-policy routes require ROLE_ADMIN and a fresh AdminMfaFilter step-up. Controller methods now also enforce an authenticated UserEntity with ROLE_ADMIN for list, issue, COD settings and every mutation. Payment destination status filters are PENDING_VERIFICATION/VERIFIED/REJECTED/ALL; order issue filters are OPEN/IN_REVIEW/RESOLVED/CLOSED/ALL. Issue status writes lock the issue, record the authenticated admin email, and refresh the seller complaint suspension state.

COD and UPI activation writes require explicit JSON Booleans (`enabled` and `active` respectively); missing or string values return 400 rather than silently disabling a setting. UPI activation remains limited to VERIFIED destinations. Destination review requires explicit `approve` and `activate` Booleans plus a nonblank 1–500 character reason; a rejected destination cannot be activated. The complaint suspension threshold must be an exact whole number from 1 through 50; fractional numeric JSON values are rejected rather than truncated. Threshold changes lock the configuration, append an audit row and recalculate seller suspension state transactionally.


## Admin seller location review

The administrator-only **POST** `/admin/sellers/{sellerId}/location` route keeps its existing request and response contract. The request body is required and `verified` must be an explicit JSON Boolean (missing, null or string values return 400); optional `latitude` and `longitude` must be supplied together as numbers, finite and within latitude -90..90 and longitude -180..180. Approving requires coordinates to exist. Optional `reason` must be text; rejection requires a nonblank reason, limited to 500 characters. A null body or non-text reason returns 400. The response retains `sellerId`, `latitude`, `longitude`, `locationVerified` and `reviewStatus`.

`AdminSellerLocationReviewService` owns seller lookup, coordinate/reason validation, seller persistence and the matching `ADMIN_ACCOUNT_AUDIT` insert in one transaction. The controller retains request binding, principal extraction and the existing `/admin/**` security boundary. The existing admin UI caller and seller address-change re-verification behavior are unchanged.


## Admin account directory and support operations

The admin account routes retain their existing HTTP paths and response shapes: GET `/admin/accounts`, PATCH `/admin/buyers/{userId}`, POST `/admin/accounts/{userId}/status`, POST `/admin/accounts/{userId}/revoke-sessions`, and GET `/admin/accounts/{userId}/audit`. The directory preserves its existing role projection and case-insensitive substring filter. Buyer updates preserve buyer-role scoping, root-admin authorization, contact uniqueness checks, field limits, response messages/statuses and audit behavior. Account status changes preserve the existing status allow-list, self/root-admin protections, reason requirement, session invalidation and audit insert. Session revocation remains self-protected and audited; audit reads remain target-user scoped.

`AdminAccountManagementService` owns the directory projection, validation, repository/JDBC operations, session invalidation and audit persistence. The controller retains HTTP binding, principal extraction and response status/body mapping. The account mutation and audit writes remain in one transaction. No session model, token format, auth bridge, schema or route contract is changed.


## Admin seller and delivery account operations

The administrator seller and delivery routes retain their existing paths and response DTOs: GET `/admin/buyers`, GET/PATCH `/admin/sellers`, GET `/admin/delivery`, GET `/admin/sellers/pending`, POST seller approve/reject, GET `/admin/delivery/pending`, and POST delivery-agent approve/reject. Seller approval still requires a verified shop-front photo, a verified GST certificate when a GST number is present, and a verified FSSAI certificate for the existing food-business category test. Rejection and delivery status changes preserve their prior status values and 404 behavior.

`AdminSellerOperationsService` owns repository reads, seller profile validation and persistence, the seller-profile audit insert, seller document approval gates, and delivery-agent status persistence. The controller retains route binding, principal extraction and HTTP response construction. Seller profile updates and their audit event remain transactional. No onboarding route, document verification, commercial terms, financial snapshots, schema or deployment behavior is changed.


## Admin demand and search analytics

The existing administrator-only **GET** `/admin/analytics/demand-trends` and **GET** `/admin/analytics/search-trends` routes retain their response DTOs, category/locality ordering and top-20 search trend window. Demand analytics continues to aggregate the same seller, product, order, buyer and active-delivery-agent repository projections; search trends continue to cover the prior 30 days.

`AdminAnalyticsService` owns the read-only repository orchestration and aggregation. The controller retains route binding and HTTP response construction. These endpoints remain read-only; no financial snapshot, order, seller, inventory or analytics retention behavior is changed.

## Seller purchase invoices — source-verified request and response contracts

All routes in this section resolve the current seller from the Bearer session. The controller requires a valid user session with the `SELLER` role and a seller profile; service queries and mutations are scoped to that resolved seller ID. A caller-supplied seller ID is not accepted. The seller must be APPROVED to upload a purchase bill and post inventory. Upload locks the seller row and rechecks APPROVED status before replacing the seller's unposted draft, serializing concurrent uploads for the same seller.

| Method and path | Request | Response | Source-backed validation and behavior |
|---|---|---|---|
| POST `/sellers/me/purchase-invoices` | Multipart form field `file`; JPG/JPEG, PNG or PDF; max 5 MiB | HTTP 201; invoice detail plus `documentType` and `message` | Empty/oversize files, unsupported MIME types and mismatched file signatures are rejected. Malware scanning is enabled by default; a non-clean result is rejected and an unavailable scanner returns 503. A duplicate file hash conflicts. A new upload replaces only the seller's prior unposted NEEDS_REVIEW draft and its lines. Upload does not create inventory. |
| GET `/sellers/me/purchase-invoices` | No body | Array of `INVOICE_ID`, `FILE_NAME`, `OCR_STATUS`, `INVOICE_STATUS`, `CREATED_AT` | Returns the seller's newest unposted invoice only (zero or one row): NEEDS_REVIEW drafts and CONFIRMED invoices that still contain at least one confirmed line without a created product. A bill remains discoverable after complete-review and disappears from this directory after its confirmed lines are posted. This is not a general historical invoice archive. |
| GET `/sellers/me/purchase-invoices/{invoiceId}` | Path `invoiceId` | Invoice header: `INVOICE_ID`, `FILE_NAME`, `CONTENT_TYPE`, `FILE_SIZE`, `OCR_STATUS`, `INVOICE_STATUS`, `CREATED_AT`; `items` array; `documentType`; optional `reviewMessage` | Header lookup is scoped by both invoice ID and authenticated seller ID. Each item exposes `ITEM_ID`, `LINE_NUMBER`, `EXTRACTED_NAME`, `EXTRACTED_QUANTITY`, `UNIT`, `PURCHASE_UNIT_COST`, `MRP`, `SELLER_PRICE`, `DISCOUNT_PERCENT`, `CONFIDENCE`, and `REVIEW_STATUS`. |
| POST `/sellers/me/purchase-invoices/{invoiceId}/retry-ocr` | No body | `invoiceId`, `ocrStatus` (`EXTRACTED` or `MANUAL_REVIEW`), `documentType`, `message` | Only the current seller-owned NEEDS_REVIEW bill can be retried, and only before any product lines exist. OCR failure remains MANUAL_REVIEW; it does not post stock. |
| POST `/sellers/me/purchase-invoices/{invoiceId}/items` | JSON `{name, quantity, unit, purchaseCost?}` | `{itemId, status: "PENDING_REVIEW"}` | Name required, trimmed, max 255 chars; quantity must be a whole number > 0 and <= 1,000,000; optional purchaseCost >= 0 and <= 10,000,000; optional unit must be nonblank and <= 50 chars. Invoice must belong to the seller and remain NEEDS_REVIEW. |
| PUT `/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}` | JSON `{quantity, mrp, sellerPrice}` | `itemId`, `purchaseCost`, `sellerPrice`, `discountPercent`, `estimatedGrossMargin` | Quantity, MRP and selling price must be positive. Selling price cannot exceed MRP. The item must be a PENDING line belonging to the specified seller-owned invoice. Review marks the line CONFIRMED and stores the computed discount. |
| POST `/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}/skip` | No body | `{itemId, status: "SKIPPED"}` | Only a PENDING line on the specified seller-owned invoice can be skipped; a missing/non-pending line returns 404. |
| POST `/sellers/me/purchase-invoices/{invoiceId}/complete-review` | No body | `invoiceId`, `status: "CONFIRMED"`, `confirmedItems`, `message` | Requires the seller-owned draft, no remaining PENDING lines, and at least one CONFIRMED line. This changes bill review status only; the response explicitly says inventory publication is not automatic. |
| POST `/sellers/me/purchase-invoices/{invoiceId}/post-to-inventory` | No body | `{invoiceId, productsAdded, status: "POSTED"}` | Requires the seller-owned NEEDS_REVIEW or review-completed CONFIRMED bill, zero remaining PENDING lines, and at least one confirmed, unlinked line. Each line needs a name, quantity, MRP and selling price; stock quantity must be a positive whole number. The service locks the seller-owned invoice header before reading confirmed/unlinked lines, checks that the seller is still APPROVED, and performs product creation, conditional line-to-product linking and final invoice status update in one transaction. Review, skip and complete-review operations take the same invoice-header lock, preventing them from racing inventory publication. This also supports the documented complete-review-then-post flow; a replay after all lines are linked has no eligible rows and conflicts rather than duplicating inventory. Replays or concurrent state changes conflict; no client retry should be made until current bill/inventory state is reconciled. |
| GET `/sellers/me/commercial-terms` | No body | Pricing model, commission rate, monthly fee and effective/status metadata | Read-only seller-scoped commercial terms. |
| GET `/sellers/me/commission-ledger` | No body | Array of ledger entry type, basis, rate, amount, description, period and creation timestamp | Read-only seller-scoped ledger projection. |
| GET `/sellers/me/subscription-invoices` | No body | Array of invoice ID, seller ID, period, amount, status, due date, payment method/reference, paid timestamp and creation timestamp | Read-only seller-scoped subscription invoice projection. |

The purchase invoice workspace uses the list, detail, upload, OCR retry, manual-line, review, skip, inventory-posting, commercial-terms, commission-ledger and subscription-invoice operations. The backend also exposes `complete-review`; the current workspace does not call it. Do not infer that review completion and inventory posting are the same state transition. The frontend DTOs preserve the actual uppercase JDBC projection keys for invoice headers/items and ledger/subscription rows, and the camel-case fields explicitly added by the read/ingestion services.

The implementation is split across `SellerBusinessController`, `SellerPurchaseInvoiceDirectoryService`, `SellerPurchaseInvoiceReadService`, `SellerPurchaseInvoiceIngestionService`, `SellerPurchaseInvoiceReviewService` and `SellerPurchaseInvoiceInventoryService`. The controller retains seller-session resolution and HTTP binding; the services own seller-scoped reads, validation, OCR ingestion, review state transitions and transactional inventory publication. No schema, Flyway, provider, deployment or financial-ledger behavior is changed by the frontend contract cleanup.



## OpenAPI request schema bindings — C2-116

Legacy endpoints that retain `Map`-based runtime binding now have explicit Springdoc request schema models. These annotations document the wire contract without changing runtime deserialization or service behavior.

- Shared schema source: `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/dto/openapi/ApiRequestSchemas.java` (53 named request models).
- Added explicit request schema bindings across 55 map-bound operations in admin account/configuration/payment/order APIs, buyer payments/returns/privacy requests, seller profile/availability/order adjustment/refund flows, seller application continuation and review, seller registration lead/OTP configuration, and delivery availability/OTP/return handover.
- The seller application form schema documents the required owner/email/phone/shop identity fields and explicitly permits additional application-specific form properties, matching the existing dynamic application JSON payload.
- The delivery configuration schema records the source validation bounds for nearby radius, seller count, route length, fee/payout, wait, OTP timeout, ETA and optional route-batching controls.
- Privacy compliance configuration is represented as a string-valued JSON object with an explicit allowlist description, not as a fictitious key/value wrapper object.
- Existing typed request DTOs for Daily Help service catalogue, professional availability, seller product and seller discount now expose field descriptions/examples and align their schema metadata with bean-validation constraints.

This closes the explicit request-body schema gap for the operations listed above; it does **not** claim that all 289 operations have complete response-property schemas. Generic Map/list response projections and remaining route-level response/error descriptions still require source-by-source response DTO reconciliation. The generated method/path parity check remains distinct from property-level parity.


The typed authentication and address request records also now carry field-level OpenAPI descriptions/examples for OTP send/verify, profile update, saved addresses and seller shop-address updates. Their existing validation annotations remain authoritative; no validation or runtime binding behavior was changed.


### C2-118 — Source-backed Map response projections

- Added 14 named response projection models in `backend-java-spring/src/main/java/com/kuraliupdates/bazaar/dto/openapi/ApiResponseSchemas.java` and bound them to 19 Map/list response operations across admin account/configuration/location review, admin order notes, privacy requests/notice metadata and seller registration OTP settings.
- Response fields were derived from the corresponding service maps and SQL aliases. The public seller-registration OTP response is documented separately from the admin settings response because it exposes `emailOtpRequired`/`mobileOtpRequired`, not the underlying `emailOtpEnabled`/`mobileOtpEnabled` names. Seller-location coordinates use a flexible schema because the controller returns an empty string when no coordinate is stored.
- These bindings improve the named response families but do not close response-property parity across all 289 operations. Other generic Map/list projections remain to be reconciled against their service/query source.


### C2-119 — Buyer payment and return response contracts

- Added nine named response schemas for buyer seller-direct payment state/options, buyer order issues, buyer return eligibility/history, seller return cases and delivery return pickup jobs.
- Bound these schemas to 19 buyer-payment and return lifecycle operations. Field names were copied from the service's `buyerView` projection and the return/payment SQL aliases; response types distinguish buyer history, seller review and delivery-partner views rather than exposing one overly broad response object.
- These source-derived response models do not alter the runtime projections. Other generic response maps across the full operation matrix remain to be reconciled.


### C2-120 — Seller application and registration lead response contracts

- Added 11 named response schemas for seller application command/read/directory projections, quarantined document upload/list/review results, and seller registration lead start/OTP/verification/callback acknowledgements.
- Bound them to 19 seller application, document-review and public registration-lead operations. The application read schema exposes only application details/status/assignment/update time; continuation-token hashes and expiry internals remain excluded. Document list projections expose metadata only, not binary document bytes.
- Corrected the public lead-start response annotation to HTTP 201 and documented the callback response separately. No runtime response payloads changed.


### C2-121 — Admin refund and financial commission response contracts

- Added source-derived response models for admin order refund requests/processing and delivery commission configuration, and bound them to the three corresponding Map-returning operations.
- The refund response distinguishes the requested amount, product commission-refund basis, state and external transaction reference; the commission response documents its configured rate and the notice that existing order snapshots remain unchanged.


### C2-122 — Seller unavailable-item adjustment and refund response contracts

- Added three source-derived response schemas for adjustment line items, seller adjustment batches and the audited seller refund-destination reveal.
- Bound them to six seller order-adjustment/refund operations. Seller list and mutation responses document only masked destination data plus a version; the explicit reveal response separately documents the decrypted UPI/GPay/bank fields and the audit-triggering user action. No response payload or refund workflow behavior changed.


### C2-123 — Seller billing, prepaid and commercial statement response contracts

- Added 17 named response schemas and bound them to 15 seller billing/payment-instruction/top-up/credit-note/adjustment/invoice operations.
- The billing summary uses lower-camel top-level Map keys and source-specific nested projections; nested SQL row maps explicitly retain their uppercase SQL column labels. Invoice details document commercial statement headers/lines, not statutory tax invoices. Payment instruction bank account data remains masked; top-up proof responses expose metadata/digest only, not file bytes.
- Added source-derived response projections for prepaid balance/ledger, top-up queue and decision, proof upload, clarification request/resubmission, manual prepaid adjustments, credit notes, monthly invoice generation and platform-fee drafts. A platform-fee draft remains inactive pending separate review.

### C2-126 — Authentication response contracts

The generated OpenAPI now binds explicit source-derived success schemas for OTP delivery, registration eligibility, CSRF bootstrap, OTP verification, session refresh, portal handoff creation/redemption, registered roles, onboarding status, current-user read/update and logout. Session projections reuse the actual UserResponse and AddressResponse DTOs. The bearer token remains optional and is omitted by first-party browser flows; handoff-only roles/role and OTP-only message are optional. Registration validation/conflict and handoff authentication/authorization error status descriptions are documented where explicitly raised by the implementation. These annotations do not change runtime response payloads or authentication behavior. Remaining generic response and route-error parity is still open.

### C2-127 — Buyer estimate and delivery route/OTP response contracts

Explicit OpenAPI success projections now cover buyer delivery estimate, active/inactive rider route including persisted route, stop and order fields, OTP resend acknowledgement and OTP verification completion count. Schemas mirror the existing controller and delivery service map keys; runtime payloads remain unchanged. Remaining generic response families and error parity are not yet complete.

### C2-128 — Buyer unavailable-item and refund response contracts

Buyer adjustment history and refund-destination submission now bind to a dedicated buyer-safe projection matching the seller order adjustment service SQL aliases and item projection. It includes masked destination only, excludes seller-only identity and encrypted destination fields, and preserves ownership/validation behavior. Other generic response and error parity remains open.


### C2-127 — Negotiation response coverage

The negotiation list, open, send and offer-response operations now document the concrete chat response, including nested message and offer fields. The notifications operation documents its concrete notification array. These schemas describe existing service output without changing runtime payloads. Other generic response families and route-specific error documentation remain pending.


### C2-129–130 — Admin, negotiation and seller document response coverage

Root-admin return-policy list/update and account-session revocation now expose source-derived response schemas, including the numeric stored returnability flag and revoked-session count. Negotiation routes document source-backed authentication, authorization, validation, not-found and conflict responses where applicable. Seller document upload, metadata, rescan and verification operations expose explicit response projections; upload documents both 201 and 202 outcomes. Seller registration draft save and delete expose their acknowledgement fields. Dynamic draft read remains unmodeled pending an explicit additional-properties contract. Other generic response families and route error parity remain open.


### C2-131–132 — Dynamic draft and administrator MFA contracts

Seller registration draft read now explicitly permits additional sanitized draft properties alongside currentStep, updatedAt and the absent-draft exists flag. Administrator MFA status, enrollment confirmation and step-up verification now expose their exact response fields; recovery codes are documented as one-time sensitive values. Enrollment already returns its typed record. No runtime authentication behavior changed.

### C2-129–131 — Admin, negotiation and delivery tracking follow-through

Added source-derived admin return-policy and session-revocation projections, negotiation route error descriptions, and delivery location-update/order-tracking response projections. Tracking fields that are conditional on live status or buyer authorization are documented as such. Removed a duplicate Java response-schema declaration discovered during the implementation review. Remaining route-level error and generic response coverage still requires reconciliation; no test cases were added.

### C2 — Administrator seller payment contract reconciliation

All ten administrator seller-payment routes now explicitly describe successful response projections and route-specific authorization or validation failures. The projections distinguish destination and COD database flags from Boolean mutation acknowledgements, include complaint policy counters and audit history, and expose seller-response timestamps on administrator order issues. Destination activation documents the verified-only conflict; uninitialized complaint policy documents its server error. Existing service behavior and response serialization remain unchanged.

Seller direct-payment destination updates, complaint responses, payment decisions and refund actions now also expose explicit request schemas while preserving the existing Map-based runtime binding.

### C2 response-contract reconciliation (38 operations)

The seller purchase-invoice/commercial, seller payment/complaint, administrator payment-destination, order financial-summary and negotiation route families have source-audited explicit success projections. Negotiation notification acknowledgement returns 204 without a response body. Purchase-invoice upload documents 503 with the standard ErrorResponse envelope when malware scanning is unavailable. Authentication/authorization filter responses are intentionally documented without an assumed JSON body. See [C2 operation matrix](C2-OPERATION-CONTRACT-MATRIX.md) and C2-136 in the cleanup plan for route-level status/schema evidence.

### C2 — Diagnostics, health and seller application audit response projections

- `GET /admin/diagnostics` returns `AdminDiagnosticsView` (200). The schema explicitly models database status, current-admin identity lookup (boolean or `UNKNOWN`), fixed server-selected table-count aliases, individual nullable counts, failed aliases, and recent Flyway history. Probe failures remain represented in the response; the endpoint remains read-only and administrator-protected.
- `GET /health/live` returns `SystemHealthProbe` (200), without database access. `GET /health` and `/health/ready` return the same projection with database readiness and deployment commit: 200 when the connection is valid, 503 when unavailable. SQL exception details are not exposed. Probe-specific fields are absent when not applicable.
- `GET /admin/seller-applications/{id}/audit` returns an array of `SellerApplicationAuditRow` (200), newest first, bounded to 200 rows. A missing application returns 404. Access remains administrator-only under the existing security and MFA rules.

These are documentation/schema changes to existing response payloads; no endpoint ownership, authentication, or runtime serialization behavior was changed.

### C2-127 — Address, MFA and compliance response contracts

- Authenticated address directory: `GET /auth/me/addresses` returns an `AddressResponse[]`; `POST /auth/me/addresses` returns 201 and the created address; `PUT /auth/me/addresses/{addressId}` and `PUT /auth/me/addresses/{addressId}/default` return the updated address or 404 for an address not found for the authenticated account.
- Administrator MFA enrollment: `POST /admin/mfa/enroll` returns the existing typed enrollment projection; the existing authentication and step-up controls are unchanged.
- Administrator privacy compliance requirements: `GET /admin/compliance/requirements` returns the stored string-keyed settings; `PUT /admin/compliance/requirements` returns `{success, settings}` and rejects missing or invalid settings with 400.
- Seller-registration OTP audit: `GET /admin/seller-registration/otp-settings/history` returns `{items}` with audit identifiers, current and previous channel flags, actor and timestamp. The requested limit remains clamped between 1 and 50.

These are documentation-only response annotations; session, role, ownership and MFA enforcement are unchanged.

### C2-128 — Search, application status, document downloads and service area

- Search analytics returns bodyless 202 for an accepted event and bodyless 400 when the query is not accepted.
- Admin seller-application status updates return the updated application view; invalid input is 400, missing application 404 and invalid or concurrent state transitions 409.
- Administrator application and seller-document downloads return binary attachments with the existing stored media type; missing documents are 404. Seller document download continues to enforce the clean-document gate.
- Seller service-area reads and updates return the typed configuration; missing configuration returns 503. Updates retain administrator authorization and coordinate/radius validation.

### C2-129 — Source-derived administrator and seller financial response projections

- Admin order history, internal notes and refunds expose their exact database columns, including actor and timestamp fields.
- Top-up proof listings expose proof identifier, filename, content type, file size, SHA-256 and upload timestamp; proof bytes remain restricted to the download operation.
- Admin seller onboarding exposes lead contact verification, assignment and callback state; activity, notes and summary use separate response projections.
- Seller credit assessment returns both the persisted policy and calculated exposure, balances, breach reasons and enforcement mode. Credit notices preserve their original database-column JSON keys.
- Seller financial reconciliation uses typed seller rows, typed paged order rows, summary totals, issue rows and invoice-email delivery status. The page keeps `items`, `total`, `page` and `size`.
- Commercial terms, subscription invoice generation/payment and debit-note issuance now have explicit success projections. Debit notes retain idempotency, outstanding balance and tax-assessment notices.

These changes document existing service results; they do not change financial calculations, authorization, transactions or persisted data.

### C2-130 — Remaining financial reconciliation and response-field descriptions

The administrator seller financial reconciliation detail response contains the immutable order snapshot, ordered financial components, seller commission ledger and seller charges. Snapshot fields follow the V67 database definition and the additional order status/payment status/placement fields selected by the read service. Component and ledger arrays preserve the exact selected database-column names.

The administrator financial report summary and seller monthly invoice preview/issuance responses now have explicit projections, including the separate tax-component array and the idempotent issuance response variants. Binary proof and invoice downloads are documented as byte responses. The onboarding OTP resend and seller credit-notice acknowledgement reuse their existing service result shapes.

All named response projection properties have explicit descriptions. These are documentation-only changes and do not alter serialization or database state.

### C2-131 — Repository-wide response-property descriptions

Native response records across address, administration, authentication, Daily Help, delivery, financial configuration, order and product domains now describe each record component. Nested analytics metrics, delivery-job items and product seller summaries are included. The shared error response describes its success flag, message, machine-readable code and timestamp. Existing directly returned seller, delivery-agent and discount response entities have source-backed field descriptions; Jackson-ignored relationships remain ignored.

The operation matrix records source reconciliation for all 289 method/path rows. Generated OpenAPI and CI outcomes must still be checked on the exact PR head before merge.
