# Frontend API dependency and DTO compatibility matrix

> **Historical evidence snapshot — not the current implementation reference.** This document records findings, test/deployment observations or component status at the baseline/date stated below. For current source behavior, use [Current State](CURRENT-STATE.md), [All Flows](ALL-FLOWS-END-TO-END.md), [API](API.md), [Database](DATABASE.md) and [Portal Functional Reference](PORTAL-FUNCTIONAL-REFERENCE.md). Revalidate any finding against current `main` before using it to change code. Historical CI/runtime results remain tied to their original commit and date.

**Baseline:** `main` after PR #495 squash merge (`57316cc1a4765c88f3432d01cf531675d90aa354`).  
**Status:** Runtime facade migration complete; legacy facade retirement proposed and guarded by repository-wide import regression test.  
**Scope:** Domain API ownership, order DTO compatibility, and safe retirement of the shared facade.

## 1. Evidence and limits

This matrix is based on the post-#495 source tree, the domain API modules, `tests/moduleBoundaries.test.ts`, the order grouping tests, and the buyer/delivery API adapters. Static source evidence does not establish external consumers or dynamically constructed module paths. No API endpoint, payload, backend DTO, database object, or runtime behavior is changed by this migration.

## 2. Runtime consumer migration — complete

| Runtime consumer | Domain API owner | Preserved behavior |
|---|---|---|
| `src/context/useBackendSync.ts` | `catalogApi`, `buyerOrdersApi`, `adminApi`, `deliveryApi` | Health fallback, buyer-order sync order, catalogue paging/filtering and search side effects |
| `src/context/useAuthBootstrap.ts` | `authApi` | Saved-token bootstrap, portal-handoff redemption, role fallback and session sequencing |
| `src/context/useAuthOperations.ts` | `authApi` | Best-effort remote logout and local session cleanup |
| `src/components/Auth/AuthPageV2.tsx` | `authApi` | LOGIN/REGISTER modes, OTP channel policy, timeout messaging and onboarding status |
| `src/components/Auth/BuyerRegistrationPage.tsx` | `authApi` | BUYER role, normalized contacts, conditional OTP and registration payload |
| `src/components/Auth/SellerRegistrationWizard.tsx` | `authApi`, `sellerApi`, `sellerOnboardingApi`, `http/apiConfig` | Seller registration payload and service-area behavior |
| `src/components/Header.tsx` | `authApi` | Target-role normalization, handoff failure and redirect flow |
| `src/features/buyer-cart-checkout/ui/CheckoutModal.tsx` | `buyerOrdersApi` | Delivery-estimate null/error handling |
| `src/features/buyer-cart-checkout/hooks/useOrderDeliveryOperations.ts` | `buyerOrdersApi`, `deliveryApi` | Single/multi-seller payload selection, idempotency fingerprint and delivery operations |

## 3. Legacy facade disposition

The post-#495 tree has migrated the nine runtime consumer groups above to domain APIs. `API_BASE_URL` is imported from `src/services/http/apiConfig.ts`; shared response types are owned by `src/services/apiTypes.ts`. The former facade only composed `authApi`, `catalogApi`, and `buyerOrdersApi`.

The facade is removed in this change. A repository-wide regression test recursively checks source, tests, E2E and scripts for static imports or dynamic imports of `/services/api`. This guards future reintroduction of facade consumers. The test intentionally does not treat historical documentation references as runtime imports.

The domain APIs remain the owners of all operations. No domain method is removed merely because it was not called through the facade. In particular, `authApi.uploadSellerDocument`, `buyerOrdersApi.cancelOrder`, and `buyerOrdersApi.trackOrder` remain part of their domain modules.

## 4. Domain ownership

| Domain module | Responsibilities | Boundary |
|---|---|---|
| `authApi.ts` | Registration checks/settings, OTP, current user, logout, portal handoff, role discovery and onboarding | Authentication/session and registration contracts |
| `catalogApi.ts` | Health and paginated product search; product normalization | Paging, incomplete-row filtering, analytics side effects and health fallback |
| `buyerOrdersApi.ts` | Buyer delivery estimate, order placement/history/cancellation/tracking | Server-authoritative order state and checkout grouping |
| `deliveryApi.ts` | Rider profile, availability, jobs, claims, pickup, OTP and route calls | Delivery authorization and operational lifecycle; no buyer checkout ownership |
| `sellerApi.ts`, `adminApi.ts`, `dailyHelpApi.ts`, `dailyHelpProviderApi.ts`, `buyerApi.ts` | Seller, admin, Daily Help and buyer operations | Keep each domain independent of the retired facade |

## 5. Product wire DTO compatibility

`BackendProduct` is declared in `src/services/apiTypes.ts` and consumed by the catalogue domain. Compatibility aliases currently accepted include:

| Concern | Accepted fields | Current normalization |
|---|---|---|
| Display name | `name`, `title` | `name || title` |
| Image | `imageUrl`, `image` | `imageUrl || image` |
| Selling price | `sellerPrice`, `price` | `sellerPrice ?? price` |
| Reference/MRP | `mrp`, `originalPrice`, `sellerPrice`, `price` | First defined value in that order |
| Stock | `stockQty`, `stock` | `stockQty ?? stock` |
| Featured | `featured`, `isFeatured` | First defined value, default false |
| Seller identity | `sellerId`, nested `seller.sellerId` | Nested seller identity takes precedence |
| Tags | `string[]`, comma-delimited string | String split on commas |

Do not canonicalize these aliases until every backend serializer and seller/admin write path has been compared. Catalogue row completeness guards, 100-row paging, normalization and analytics behavior are compatibility requirements.

## 6. Shared order DTO and mapper — retained

`src/entities/orderMapping.ts` exports `BackendOrder` and `mapBackendOrder`. It has two production consumers:
- `buyerOrdersApi.getMyOrders()` maps buyer order history and groups seller child orders with `groupCheckoutOrders`.
- `deliveryApi` adapts available and assigned delivery-job DTOs into mapper input.

The mapper remains shared because buyer and delivery screens currently consume the shared `Order` UI projection. Replacing it safely requires separate buyer-order and delivery-task view models, not simply deleting the mapper.

### Confirmed compatibility behavior

| Concern | Accepted shape / fallback | Output |
|---|---|---|
| Identifier | `orderId` or legacy `id` | First non-empty identifier |
| Payable | `finalPayable` or `totalAmount` | Final payable takes precedence |
| Subtotal | Runtime `subtotal`, otherwise `totalAmount` | Numeric value with zero fallback |
| Locality | Delivery/seller locality | Defaults to Kurali |
| Payment | Optional payment method/status | Defaults COD / pending |
| Status | Optional backend status | Defaults READY_FOR_PICKUP and lowercases |
| Fulfilment | DELIVERY / STORE_PICKUP | Defaults DELIVERY |
| OTP | Optional delivery OTP | Mapped for the shared order model; consumers must retain stage-gated visibility |
| Items | Backend item array | Passed to shared UI model; structural validation is not performed here |
| Delivery metadata | Agent, batch, checkout group, distance | Preserved in shared projection |

### Test coverage

- `tests/orderGrouping.test.ts` covers checkout grouping, mixed child statuses, aggregation, store pickup and OTP stripping from grouped snapshots.
- `tests/deliveryApi.test.ts` covers route endpoint and authenticated-session behavior.
- `tests/orderMapping.test.ts` adds direct mapper compatibility assertions for legacy/current identifiers, amount precedence, defaults and delivery metadata.
- `tests/moduleBoundaries.test.ts` checks that no source/test/E2E/script module imports the retired facade.

## 7. Completion gates

- [x] Migrate all nine known runtime consumer groups to owning domain APIs (PRs #494 and #495).
- [x] Keep API configuration and shared response types in their dedicated modules.
- [x] Remove the now-unreferenced compatibility facade.
- [x] Add a recursive static-import regression guard across source, tests, E2E and scripts.
- [x] Add direct order-mapper compatibility tests.
- [x] Retain buyer/delivery mapper until view-model separation and parity coverage exist.
- [ ] Independently verify external consumers, generated bundles, or runtime-computed import paths; these cannot be established by repository static import scanning.

## 8. Explicit non-goals

- No endpoint, request payload, OTP policy, checkout behavior, payment behavior, tax/commission calculation, backend DTO, database object or migration is changed.
- No Oracle connection, schema query, reset or live-data query is performed.
- No deployment is triggered.
