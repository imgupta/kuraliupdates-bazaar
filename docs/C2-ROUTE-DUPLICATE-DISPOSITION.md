# C2 route duplicate and alias disposition

**Reviewed against:** the 289-operation matrix at PR #518 head `1935a10efb28050f2dce6a28abb4bcfa5756dc11`  
**Date:** 24 December 2026

## Exact duplicate operations

The operation matrix contains 289 rows and 289 unique HTTP-method/path pairs. No exact duplicate method/path operation is present. Paths that occur with multiple HTTP methods are intentional REST resource operations (for example GET/PUT configuration, GET/POST collection, and GET/POST notes); they are not duplicate routes.

## Confirmed alias

| Route | Handler | Disposition |
|---|---|---|
| GET `/seller-registration/otp-settings` | `SellerRegistrationOtpConfigController.publicSettings` | Retain as canonical public registration OTP policy route. |
| GET `/registration/otp-settings` | `SellerRegistrationOtpConfigController.publicSettings` | Retain as backward-compatible alias. The matrix records no distinct current caller, but does not establish that external/older clients no longer depend on it. Both paths intentionally share the same two-flag response projection and have no independent side effects. |

The alias is not removed: absence of a discovered frontend caller is insufficient evidence that an externally consumed public route is safe to delete. Removal requires a separately approved deprecation decision and caller/traffic evidence.

## Security-sensitive paths deliberately retained

- Public and admin seller-registration OTP settings are separate routes with different response projections and authorization requirements; they are not interchangeable.
- Public seller-service-area GET and admin-only PUT share a path but have distinct HTTP methods and security semantics. PUT retains its explicit ROLE_ADMIN controller guard; do not move it under or infer `/admin/**` step-up behavior.
- Admin and applicant seller-application routes are intentionally distinct because they use different authorization and continuation-token rules.
- Seller-scoped and admin-scoped invoice/document routes remain distinct because their ownership and authorization models differ.

## Conclusion

No exact duplicate HTTP operation is eligible for consolidation. The one confirmed public OTP alias is intentionally retained for backward compatibility. No route was deleted or changed as part of this audit.