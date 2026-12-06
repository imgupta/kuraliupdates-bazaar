# Frontend API dependency and DTO compatibility matrix

**Baseline:** `main` after Workstream 0 audit merge, 4 December 2026.  
**Status:** Source-level dependency inventory; not a code-removal authorization.  
**Scope:** Shared API facade consumers, domain API ownership, order mapping, and product wire-field aliases.

## 1. Evidence and limits

This register is based on the current source files `src/services/api.ts`, `src/services/apiTypes.ts`, `src/entities/orderMapping.ts`, the domain API modules, repository-wide symbol search, and `tests/moduleBoundaries.test.ts`.

A source import or symbol match proves a static dependency at this baseline. It does not prove the absence of dynamic imports, runtime configuration references, external consumers, or backend response variants. No application code or behavior is changed by this document.

## 2. Shared facade: confirmed consumers

`src/services/api.ts` composes `authApi`, `catalogApi`, and `buyerOrdersApi` into `bazaarApi`. It also re-exports `API_BASE_URL`, `BackendHealthResponse`, and `BackendProduct`.

| Consumer | Confirmed facade use | Target domain owner | Migration note |
|---|---|---|---|
| `src/context/useBackendSync.ts` | `checkHealth`, `getMyOrders`, `searchProducts` | `catalogApi`, `buyerOrdersApi` | Split imports by method; retain sync orchestration and fallback behavior. |
| `src/context/useAuthBootstrap.ts` | `getMe`, `redeemPortalHandoff`, `getRegisteredRoles` | `authApi` | Preserve bootstrap sequencing and session handling. |
| `src/context/useAuthOperations.ts` | `logout` | `authApi` | Preserve best-effort logout semantics and local session cleanup. |
| `src/components/Auth/AuthPageV2.tsx` | Authentication and registration calls | `authApi` | Enumerate every method at call sites before replacing import. |
| `src/components/Auth/BuyerRegistrationPage.tsx` | Registration/identity verification calls | `authApi` | Preserve validation order and OTP policy. |
| `src/components/Auth/SellerRegistrationWizard.tsx` | `verifyOtp`; also imports `API_BASE_URL` | `authApi` plus `http/apiConfig` | Move the type/value import independently; do not change registration payload. |
| `src/components/Header.tsx` | `createPortalHandoff` and role/session operations | `authApi` | Preserve portal handoff behavior and role casing. |
| `src/features/buyer-cart-checkout/ui/CheckoutModal.tsx` | `getBuyerDeliveryEstimate` | `buyerOrdersApi` | Confirmed: `buyerOrdersApi` implements the method and `src/services/api.ts` spreads `buyerOrdersApi` into `bazaarApi`; the existing call is valid. |
| `src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations.ts` | `placeOrder` | `buyerOrdersApi` | Delivery actions already use `deliveryApi`; keep commercial order placement separate. |

Additional test dependencies:
- `tests/portalEntryPoints.test.ts` asserts registration OTP settings and send-OTP calls through `bazaarApi`.
- `tests/moduleBoundaries.test.ts` asserts domain ownership boundaries and compatibility module exports.

**Discrepancy audit result — resolved:** `CheckoutModal.tsx` calls `bazaarApi.getBuyerDeliveryEstimate()`. The method is implemented by `src/services/domains/buyerOrdersApi.ts`, and `src/services/api.ts` includes `...buyerOrdersApi` in the `bazaarApi` object. The facade therefore exposes this method as expected. No runtime fix is required; retain the existing call until the consumer is deliberately migrated to a direct `buyerOrdersApi` import.

## 3. Domain ownership already established

| Domain module | Confirmed responsibilities in source | Boundary to preserve |
|---|---|---|
| `src/services/domains/authApi.ts` | Registration checks/settings, OTP send/verify, seller document upload, current user, logout, portal handoff, registered roles, onboarding status | Authentication/session and registration payload semantics |
| `src/services/domains/catalogApi.ts` | Health probe and paginated product search; maps backend product rows into frontend `Product` | Paging, incomplete-row filtering, analytics side effect, fallback health response |
| `src/services/domains/buyerOrdersApi.ts` | Buyer order HTTP operations and buyer order-history mapping/grouping | Server-authoritative order creation/status and checkout grouping |
| `src/services/domains/deliveryApi.ts` | Delivery profile/jobs/claim/pickup/OTP operations; adapts delivery responses to shared order model | Delivery authorization and lifecycle contracts; no buyer checkout ownership |
| `src/services/domains/sellerApi.ts`, `adminApi.ts`, `dailyHelpApi.ts`, `dailyHelpProviderApi.ts`, `buyerApi.ts` | Seller, admin, Daily Help provider/customer, and buyer domain operations | Keep these domain APIs independent of `bazaarApi`; current module-boundary tests assert this |

## 4. Product wire DTO: observed aliases and normalization

Current `BackendProduct` declares these alternative fields:

| Concern | Fields accepted by `BackendProduct` | Current normalization in `catalogApi.searchProducts` | Open proof |
|---|---|---|---|
| Display name | `name`, `title` | `name || title` | Verify all backend product response DTOs and all UI consumers before declaring one canonical field. |
| Image | `imageUrl`, `image` | `imageUrl || image` | Verify backend serialization and seller/admin upload paths. |
| Selling price | `sellerPrice`, `price` | `sellerPrice ?? price` | Verify seller-direct price and historical catalogue rows. |
| Reference/MRP price | `mrp`, `originalPrice`, `sellerPrice`, `price` | `mrp ?? originalPrice ?? sellerPrice ?? price` | Confirm business meaning; do not collapse fields solely because values often match. |
| Stock | `stockQty`, `stock` | `stockQty ?? stock` | Verify inventory update and reservation response shapes. |
| Featured flag | `featured`, `isFeatured` | `featured ?? isFeatured ?? false` | Verify catalogue and admin response variants. |
| Seller identity | `sellerId`, nested `seller.sellerId` | Nested seller ID takes precedence | Verify all catalogue endpoint variants and seller projections. |
| Seller delivery metadata | Nested seller locality, distance, rating, base fee and free-delivery threshold | Mapped into frontend seller fields; defaults are applied for fee/threshold | Confirm backend source and whether defaults are product policy or presentation fallback. |
| Tags | `string[]` or comma-delimited `string` | String is split on commas | Verify stored format and escaping semantics. |

The catalogue client rejects incomplete rows unless product ID, name/title, seller identity, finite non-negative price, and finite stock are present. It fetches pages of 100 until a short page is returned. Any DTO cleanup must preserve those guards, paging, mapping, and analytics behavior unless a separately tested product decision changes them.

## 5. Shared order DTO and mapper: active compatibility boundary

`src/entities/orderMapping.ts` exports `BackendOrder` and `mapBackendOrder`. Direct source consumers are:
- `src/services/domains/buyerOrdersApi.ts`, which maps buyer order history and then calls `groupCheckoutOrders`.
- `src/services/domains/deliveryApi.ts`, which converts delivery job response variants to mapper input and maps available/assigned jobs.
- `tests/moduleBoundaries.test.ts`, which asserts the mapper remains exported.

Observed compatibility behavior in the mapper:

| Concern | Accepted fields/fallback | Current output behavior |
|---|---|---|
| Identifier | `orderId` or `id` | `orderId || id || ''` |
| Payable amount | `finalPayable` or `totalAmount` | `finalPayable ?? totalAmount ?? 0` |
| Subtotal | Optional runtime `subtotal`, else `totalAmount` | Numeric conversion with zero fallback |
| Delivery locality | `deliveryLocality` | Defaults to `Kurali` |
| Seller locality | `sellerLocality`, else delivery locality | Defaults to `Kurali` |
| Payment method/status | Optional status values | Defaults to `COD` and `pending` |
| Order status | Optional `status` | Defaults to `READY_FOR_PICKUP`, then lowercases |
| Fulfilment | `DELIVERY` or `STORE_PICKUP` | Defaults to `DELIVERY` |
| OTP | Optional `deliveryOtp` | Maps to UI model; visibility must remain stage-gated by consuming UI/backend policy |
| Items | Backend item array | Cast to shared UI item shape; not structurally validated here |
| Delivery metadata | Agent ID, batch ID, checkout group ID, distance | Preserved in shared UI order projection |

**Disposition:** retain the mapper. A future replacement should introduce distinct buyer-order and delivery-task view models, enumerate all backend DTO variants, add parity tests for all fields used by each portal, and migrate both consumers in one coordinated change. Do not remove the mapper or relax OTP visibility based on this inventory.

## 6. Safe next implementation sequence

1. The `getBuyerDeliveryEstimate` source trace is complete: `buyerOrdersApi` owns the method and the compatibility facade exports it through object spread.
2. Build a method-by-method facade consumer matrix, including exact imports and exported method owners.
3. Add tests that assert domain API parity for each migrated consumer.
4. Migrate one consumer group at a time to direct domain imports without changing request payloads, timeout behavior, paging, fallback behavior, or side effects.
5. Re-run frontend type-check, unit/module-boundary tests, and E2E coverage.
6. Only after all imports and compatibility exports have zero consumers, propose a separate PR to retire `src/services/api.ts`.

## 7. Explicit non-goals

- No facade, DTO field, mapper, endpoint, compatibility fallback, API payload, or database object is removed here.
- No buyer/seller/delivery lifecycle, OTP, checkout, payment, tax, commission, refund, or return behavior is changed.
- No Oracle connection, migration, reset, or live-data query is performed.
- No deployment is triggered by this source inventory.
