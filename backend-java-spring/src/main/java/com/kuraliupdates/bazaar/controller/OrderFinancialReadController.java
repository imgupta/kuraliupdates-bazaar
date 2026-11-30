package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.OrderFinancialReadService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class OrderFinancialReadController {
    private final OrderFinancialReadService financialReadService;
    private final AuthService authService;
    private final SellerRepository sellers;

    @GetMapping("/buyers/orders/{orderId}/financial-summary")
    public Map<String, Object> buyerFinancialSummary(@PathVariable String orderId,
                                                      Authentication authentication) {
        UserEntity buyer = requireBuyer(authentication);
        return financialReadService.buyerSummary(orderId, buyer.getUserId());
    }

    @GetMapping("/sellers/me/orders/{orderId}/financial-summary")
    public Map<String, Object> sellerFinancialSummary(
            @PathVariable String orderId,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        String token = authorization != null && authorization.startsWith("Bearer ")
                ? authorization.substring(7).trim() : null;
        UserEntity user = authService.requireUser(token);
        if (!"SELLER".equalsIgnoreCase(authService.requireSessionRole(token))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "An active seller session is required");
        }
        SellerEntity seller = sellers.findByUserId(user.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Seller profile required"));
        return financialReadService.sellerSummary(orderId, seller.getSellerId());
    }

    private UserEntity requireBuyer(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserEntity user)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated buyer session is required");
        }
        boolean buyerSession = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(authority -> "ROLE_BUYER".equalsIgnoreCase(authority));
        if (!buyerSession) {
            throw new ApiException(HttpStatus.FORBIDDEN, "The active session is not authorized for buyer order actions");
        }
        return user;
    }
}
