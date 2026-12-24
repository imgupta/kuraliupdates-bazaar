package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.dto.address.AddressRequest;
import com.kuraliupdates.bazaar.dto.address.AddressResponse;
import com.kuraliupdates.bazaar.dto.auth.ProfileUpdateRequest;
import com.kuraliupdates.bazaar.dto.auth.SendOtpRequest;
import com.kuraliupdates.bazaar.dto.auth.UserResponse;
import com.kuraliupdates.bazaar.dto.auth.VerifyOtpRequest;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.config.SessionAuthenticationFilter;
import com.kuraliupdates.bazaar.service.BuyerAddressService;
import com.kuraliupdates.bazaar.entity.PortalHandoffEntity;
import com.kuraliupdates.bazaar.service.PortalHandoffService;
import com.kuraliupdates.bazaar.exception.ApiException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;



@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {
    private static final Logger log = LoggerFactory.getLogger(AuthController.class);
    private final AuthService authService;
    private final BuyerAddressService addressService;
    private final PortalHandoffService portalHandoffService;

    @PostMapping("/send-otp")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "OTP delivery acknowledged", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AuthOtpSendResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid OTP identifier or channel", content = @io.swagger.v3.oas.annotations.media.Content)
    public ResponseEntity<Map<String, Object>> sendOtp(@Valid @RequestBody SendOtpRequest request) {
        log.info("auth.event=otp_send_started type={} mode={}", safeLabel(request.type()), safeLabel(request.mode()));
        AuthService.OtpSendResult result =
                authService.sendOtp(request.identifier(), request.type(), request.mode());
        log.info("auth.event=otp_send_succeeded type={} mode={}", result.type(), safeLabel(request.mode()));

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "A 6-digit verification code has been sent",
                "identifier", result.identifier(),
                "type", result.type(),
                "expiresInSeconds", result.expiresInSeconds(),
                "resendAfterSeconds", result.resendAfterSeconds()
        ));
    }

    @PostMapping("/registration-check")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Registration eligibility", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AuthRegistrationCheckResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid or missing registration identifiers", content = @io.swagger.v3.oas.annotations.media.Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Identity conflict or role already registered", content = @io.swagger.v3.oas.annotations.media.Content)
    public ResponseEntity<Map<String, Object>> registrationCheck(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Email, phone and role used for registration eligibility check", required = false, content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.AuthRegistrationCheck.class))) @RequestBody(required = false) Map<String, String> request) {
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email, mobile number and role are required");
        }
        return ResponseEntity.ok(authService.registrationCheck(
                request.get("email"), request.get("phone"), request.get("role")));
    }

    @GetMapping("/csrf")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "CSRF bootstrap acknowledged", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AuthSuccessResult.class)))
    public ResponseEntity<Map<String, Object>> csrfBootstrap() {
        return ResponseEntity.ok(Map.of("success", true));
    }

    @PostMapping("/verify-otp")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Authenticated session", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AuthSessionResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid OTP request", content = @io.swagger.v3.oas.annotations.media.Content)
    public ResponseEntity<Map<String, Object>> verifyOtp(@Valid @RequestBody VerifyOtpRequest request,
                                                         HttpServletRequest httpRequest) {
        String mode = request.mode() == null ? "LOGIN" : request.mode().trim().toUpperCase(java.util.Locale.ROOT);
        log.info("auth.event=otp_verify_started mode={}", safeLabel(mode));
        AuthService.AuthResult result = authService.verifyOtp(request,
                isFirstPartyBrowserOrigin(httpRequest.getHeader(HttpHeaders.ORIGIN)));
        log.info("auth.event=otp_verify_succeeded mode={} role={}", safeLabel(mode),
                result.user() == null ? "UNKNOWN" : safeLabel(result.user().role()));
        return authResponse(result, httpRequest);
    }

    /** Rotate the browser session credential before its idle window expires. */
    @PostMapping("/refresh")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Refreshed authenticated session", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AuthSessionResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Session cannot be refreshed", content = @io.swagger.v3.oas.annotations.media.Content)
    public ResponseEntity<Map<String, Object>> refreshSession(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            HttpServletRequest httpRequest) {
        String nextToken = authService.refreshSession(bearerToken(authorization));
        UserResponse user = authService.currentUser(nextToken);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("authenticated", true);
        if (!isFirstPartyBrowserOrigin(httpRequest.getHeader(HttpHeaders.ORIGIN))) {
            response.put("token", nextToken);
        }
        response.put("user", user);
        response.put("addresses", user.addresses());
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, sessionCookie(nextToken).toString()).body(response);
    }

    /**
     * Creates a short-lived, one-time code for moving an authenticated session
     * between the separate role portal origins. The bearer token is never placed
     * in the redirect URL.
     */
    @PostMapping("/portal-handoff")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "One-time handoff created", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AuthPortalHandoffResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Requested role is not registered", content = @io.swagger.v3.oas.annotations.media.Content)
    public ResponseEntity<Map<String, Object>> createPortalHandoff(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Target registered role for portal handoff", required = false, content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.AuthPortalHandoffCreate.class))) @RequestBody(required = false) Map<String, String> body) {
        String token = bearerToken(authorization);
        if (token == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required to switch profiles");
        }
        String requestedRole = body == null ? null : body.get("role");
        String role = requestedRole == null ? "" : requestedRole.trim().toUpperCase();
        List<String> roles = authService.registeredRoles(token);
        if (role.isBlank() || !roles.contains(role)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This account is not authorized for that profile");
        }

        String code = portalHandoffService.create(token, role);
        return ResponseEntity.ok(Map.of("success", true, "code", code, "role", role,
                "expiresInSeconds", PortalHandoffService.TTL_SECONDS));
    }

    /** Redeems a handoff code once and returns the authenticated session to the target portal. */
    @PostMapping("/portal-handoff/redeem")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Portal handoff redeemed", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AuthSessionResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Missing handoff code", content = @io.swagger.v3.oas.annotations.media.Content)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Expired or already used handoff", content = @io.swagger.v3.oas.annotations.media.Content)
    public ResponseEntity<Map<String, Object>> redeemPortalHandoff(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "One-time portal handoff code", required = false, content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.AuthPortalHandoffRedeem.class))) @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest httpRequest) {
        String code = body == null ? null : body.get("code");
        if (code == null || code.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A portal handoff code is required");
        }
        PortalHandoffEntity handoff = portalHandoffService.consume(code)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "This profile-switch link has expired or was already used"));

        String targetSession = authService.createPortalSessionFromHash(handoff.getSessionToken(), handoff.getRole());
        List<String> roles = authService.registeredRoles(targetSession);
        UserResponse user = authService.currentUser(targetSession);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("authenticated", true);
        if (!isFirstPartyBrowserOrigin(httpRequest.getHeader(HttpHeaders.ORIGIN))) {
            response.put("token", targetSession); // compatibility for non-browser staging clients
        }
        response.put("user", user);
        response.put("addresses", user.addresses());
        response.put("roles", roles);
        response.put("role", handoff.getRole());
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, sessionCookie(targetSession).toString()).body(response);
    }

    @GetMapping("/me/roles")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Registered account roles", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AuthRolesResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content)
    public ResponseEntity<Map<String, Object>> registeredRoles(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "roles", authService.registeredRoles(bearerToken(authorization))
        ));
    }

    @GetMapping("/onboarding-status")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Role onboarding status", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AuthOnboardingResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content)
    public ResponseEntity<Map<String, Object>> onboardingStatus(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(value = "role", required = false) String role) {
        AuthService.OnboardingStatus status =
                authService.onboardingStatus(bearerToken(authorization), role);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "role", status.role(),
                "status", status.status()
        ));
    }

    @GetMapping("/me")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Current authenticated user", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AuthSessionResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content)
    public ResponseEntity<Map<String, Object>> currentUser(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            HttpServletRequest request) {
        String token = bearerToken(authorization);
        UserResponse user = authService.currentUser(token);
        ResponseEntity.BodyBuilder response = ResponseEntity.ok();
        if (token != null && !isFirstPartyBrowserOrigin(request.getHeader(HttpHeaders.ORIGIN))) {
            // Legacy non-browser clients continue using bearer auth. Browser-origin
            // calls are upgraded by OTP/handoff; never echo the token in JSON.
            response.header(HttpHeaders.SET_COOKIE, sessionCookie(token).toString());
        } else if (token != null) {
            response.header(HttpHeaders.SET_COOKIE, sessionCookie(token).toString());
        }
        return response.body(Map.of("success", true, "authenticated", true,
                "user", user, "addresses", user.addresses()));
    }

    @PutMapping("/me")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated authenticated user", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AuthSessionResult.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required", content = @io.swagger.v3.oas.annotations.media.Content)
    public ResponseEntity<Map<String, Object>> updateCurrentUser(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody ProfileUpdateRequest request) {
        UserResponse user = authService.updateCurrentUser(bearerToken(authorization), request);
        return userResponse(user);
    }

    @GetMapping("/me/addresses")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Addresses owned by the authenticated account", content = @io.swagger.v3.oas.annotations.media.Content(array = @io.swagger.v3.oas.annotations.media.ArraySchema(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.address.AddressResponse.class))))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated account session required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public ResponseEntity<List<AddressResponse>> getAddresses(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        UserResponse user = authService.currentUser(bearerToken(authorization));
        return ResponseEntity.ok(user.addresses());
    }

    @PostMapping("/me/addresses")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Address created for the authenticated account", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.address.AddressResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated account session required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Address request failed validation", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public ResponseEntity<AddressResponse> createAddress(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody AddressRequest request) {
        String userId = authService.requireUser(bearerToken(authorization)).getUserId();
        return ResponseEntity.status(HttpStatus.CREATED).body(addressService.create(userId, request));
    }

    @PutMapping("/me/addresses/{addressId}")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Updated address owned by the authenticated account", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.address.AddressResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated account session required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Address not found for the authenticated account", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Address request failed validation", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public ResponseEntity<AddressResponse> updateAddress(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String addressId,
            @Valid @RequestBody AddressRequest request) {
        String userId = authService.requireUser(bearerToken(authorization)).getUserId();
        return addressService.update(userId, addressId, request)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/me/addresses/{addressId}/default")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Default address selected for the authenticated account", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.address.AddressResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authenticated account session required", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Address not found for the authenticated account", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.api.ErrorResponse.class)))
    public ResponseEntity<AddressResponse> setDefaultAddress(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String addressId) {
        String userId = authService.requireUser(bearerToken(authorization)).getUserId();
        return addressService.setDefault(userId, addressId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/logout")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Session logout acknowledged", content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiResponseSchemas.AuthLogoutResult.class)))
    public ResponseEntity<Map<String, Object>> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Optional legacy bearer token; browser clients use the HttpOnly session cookie", required = false, content = @io.swagger.v3.oas.annotations.media.Content(schema = @io.swagger.v3.oas.annotations.media.Schema(implementation = com.kuraliupdates.bazaar.dto.openapi.ApiRequestSchemas.AuthLogout.class))) @RequestBody(required = false) Map<String, String> body) {
        String token = bearerToken(authorization);
        if (token == null && body != null) token = body.get("token");
        authService.logout(token);
        ResponseCookie cleared = ResponseCookie.from(SessionAuthenticationFilter.SESSION_COOKIE, "")
                .httpOnly(true).secure(true).sameSite("Lax").path("/").maxAge(0).build();
        ResponseCookie clearedAdminStepUp = ResponseCookie.from(AdminMfaController.STEP_UP_COOKIE, "")
                .httpOnly(true).secure(true).sameSite("Lax").path("/").maxAge(0).build();
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cleared.toString(), clearedAdminStepUp.toString())
                .body(Map.of("success", true, "message", "Successfully logged out"));
    }

    private ResponseEntity<Map<String, Object>> authResponse(AuthService.AuthResult result, HttpServletRequest request) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("authenticated", true);
        if (!isFirstPartyBrowserOrigin(request.getHeader(HttpHeaders.ORIGIN))) {
            response.put("token", result.token()); // compatibility for non-browser staging clients
        }
        response.put("user", result.user());
        response.put("addresses", result.user().addresses());
        response.put("message", result.message());
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, sessionCookie(result.token()).toString()).body(response);
    }

    private ResponseCookie sessionCookie(String token) {
        return ResponseCookie.from(SessionAuthenticationFilter.SESSION_COOKIE, token)
                .httpOnly(true).secure(true).sameSite("Lax").path("/")
                .maxAge(java.time.Duration.ofMinutes(30)).build();
    }

    private boolean isFirstPartyBrowserOrigin(String origin) {
        return origin != null && java.util.Set.of(
                "https://kuraliupdates.com", "https://www.kuraliupdates.com",
                "https://bazaar.kuraliupdates.com", "https://buyer.kuraliupdates.com",
                "https://seller.kuraliupdates.com", "https://delivery.kuraliupdates.com",
                "https://admin.kuraliupdates.com", "https://dailyhelp.kuraliupdates.com",
                "http://localhost:3000", "http://localhost:4200", "http://localhost:5173"
        ).contains(origin);
    }

    private String safeLabel(String value) {
        if (value == null || value.isBlank()) return "UNKNOWN";
        return value.trim().replaceAll("[^A-Za-z0-9_-]", "").substring(0,
                Math.min(value.trim().replaceAll("[^A-Za-z0-9_-]", "").length(), 24));
    }

    private ResponseEntity<Map<String, Object>> userResponse(UserResponse user) {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "authenticated", true,
                "user", user,
                "addresses", user.addresses()
        ));
    }

    private String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) return null;
        String token = authorization.substring(7).trim();
        return token.isBlank() ? null : token;
    }
}
