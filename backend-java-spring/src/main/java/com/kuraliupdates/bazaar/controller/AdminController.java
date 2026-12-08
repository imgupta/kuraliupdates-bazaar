package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.dto.admin.AdminBuyerResponse;
import com.kuraliupdates.bazaar.dto.admin.AdminSellerResponse;
import com.kuraliupdates.bazaar.dto.admin.AdminDeliveryAgentResponse;
import com.kuraliupdates.bazaar.dto.admin.AdminAnalyticsResponse;
import com.kuraliupdates.bazaar.entity.OrderEntity;
import java.math.BigDecimal;
import java.util.HashMap;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.DeliveryAgentEntity;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import com.kuraliupdates.bazaar.repository.UserRepository;
import com.kuraliupdates.bazaar.repository.ProductRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.repository.SellerDocumentRepository;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import com.kuraliupdates.bazaar.repository.SearchTrendRepository;
import com.kuraliupdates.bazaar.dto.admin.AdminSearchTrendResponse;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpServiceAdminRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpServiceAdminResponse;
import com.kuraliupdates.bazaar.service.DailyHelpService;
import com.kuraliupdates.bazaar.service.ReturnPolicyService;
import com.kuraliupdates.bazaar.service.DailyHelpConfigurationService;
import com.kuraliupdates.bazaar.service.DeliveryConfigurationService;
import com.kuraliupdates.bazaar.service.AdminSellerLocationReviewService;
import com.kuraliupdates.bazaar.service.AdminAccountManagementService;
import com.kuraliupdates.bazaar.repository.DailyHelpProfessionalRepository;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpProfessionalResponse;
import org.springframework.data.domain.PageRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@Tag(name = "Admin Operations & Analytics Microservice", description = "Seller approval workflow, city analytics & demand insights")
public class AdminController {

    private final SellerRepository sellerRepository;
    private final SellerDocumentRepository sellerDocumentRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final DeliveryAgentRepository deliveryAgentRepository;
    private final UserRepository userRepository;
    private final SearchTrendRepository searchTrendRepository;
    private final DailyHelpService dailyHelpService;
    private final DailyHelpProfessionalRepository dailyHelpProfessionalRepository;
    private final JdbcTemplate jdbcTemplate;
    private final ReturnPolicyService returnPolicyService;
    private final DailyHelpConfigurationService dailyHelpConfigurationService;
    private final DeliveryConfigurationService deliveryConfigurationService;
    private final AdminSellerLocationReviewService adminSellerLocationReviewService;
    private final AdminAccountManagementService adminAccountManagementService;

    @GetMapping("/buyers")
    @Operation(summary = "Get registered buyer accounts for the root admin")
    public ResponseEntity<List<AdminBuyerResponse>> getBuyers() {
        List<AdminBuyerResponse> buyers = userRepository.findByRoleIgnoreCaseOrderByCreatedAtDesc("BUYER")
                .stream()
                .map(user -> new AdminBuyerResponse(
                        user.getUserId(),
                        user.getName(),
                        user.getEmail(),
                        user.getPhone(),
                        user.getLocality(),
                        user.getAddress(),
                        user.getFormattedAddress(),
                        user.getIsVerified(),
                        user.getCreatedAt(),
                        user.getLastLogin()))
                .toList();
        return ResponseEntity.ok(buyers);
    }

    @GetMapping("/sellers")
    @Operation(summary = "Get all seller accounts from the database")
    public ResponseEntity<List<AdminSellerResponse>> getAllSellers() {
        return ResponseEntity.ok(sellerRepository.findAll().stream().map(AdminSellerResponse::from).toList());
    }

    @PatchMapping("/sellers/{sellerId}")
    @Transactional
    @Operation(summary = "Update editable seller profile fields from the root admin desk")
    public ResponseEntity<AdminSellerResponse> updateSellerProfile(@PathVariable String sellerId, @RequestBody Map<String,String> request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication == null ? null : authentication.getPrincipal();
        com.kuraliupdates.bazaar.entity.UserEntity actor = principal instanceof com.kuraliupdates.bazaar.entity.UserEntity u ? u : null;
        if (actor == null || !Integer.valueOf(1).equals(actor.getIsAdmin()))
            throw new com.kuraliupdates.bazaar.exception.ApiException(org.springframework.http.HttpStatus.FORBIDDEN, "Root administrator access is required" );
        SellerEntity seller = sellerRepository.findById(sellerId).orElseThrow(() -> new com.kuraliupdates.bazaar.exception.ApiException(org.springframework.http.HttpStatus.NOT_FOUND, "Seller not found"));
        String storeName = request.getOrDefault("storeName", seller.getStoreName()).trim();
        String ownerName = request.getOrDefault("ownerName", seller.getOwnerName()).trim();
        String phone = request.getOrDefault("phone", seller.getPhone()).replaceAll("\\D", "");
        String category = request.getOrDefault("category", seller.getCategory()).trim();
        String address = request.getOrDefault("address", seller.getAddress()).trim();
        String locality = request.getOrDefault("locality", seller.getLocality()).trim();
        String description = request.getOrDefault("description", seller.getDescription() == null ? "" : seller.getDescription()).trim();
        if (storeName.isBlank() || storeName.length() > 255 || ownerName.isBlank() || ownerName.length() > 150 || category.isBlank() || category.length() > 100 || phone.length() < 10 || phone.length() > 15 || address.isBlank() || address.length() > 500 || locality.isBlank() || locality.length() > 150 || description.length() > 4000)
            throw new com.kuraliupdates.bazaar.exception.ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "Check required seller fields and maximum lengths");
        Map<String,String> before = new LinkedHashMap<>();
        before.put("storeName", seller.getStoreName()); before.put("ownerName", seller.getOwnerName()); before.put("phone", seller.getPhone()); before.put("category", seller.getCategory()); before.put("address", seller.getAddress()); before.put("locality", seller.getLocality()); before.put("description", seller.getDescription() == null ? "" : seller.getDescription());
        seller.setStoreName(storeName); seller.setOwnerName(ownerName); seller.setPhone(phone); seller.setCategory(category); seller.setAddress(address); seller.setLocality(locality); seller.setDescription(description);
        SellerEntity saved = sellerRepository.save(seller);
        jdbcTemplate.update("INSERT INTO ADMIN_ACCOUNT_AUDIT (AUDIT_ID,ACTOR_USER_ID,ACTOR_EMAIL,TARGET_USER_ID,TARGET_EMAIL,ACTION,PREVIOUS_STATUS,NEW_STATUS,REASON,OCCURRED_AT) VALUES (?,?,?,?,?,?,?,?,?,?)",
                UUID.randomUUID().toString(), actor.getUserId(), actor.getEmail(), seller.getUserId(), seller.getEmail(), "SELLER_PROFILE_UPDATE", seller.getStatus(), seller.getStatus(), "Seller profile fields updated: " + before.keySet().stream().filter(k -> !java.util.Objects.equals(before.get(k), switch(k) { case "storeName" -> storeName; case "ownerName" -> ownerName; case "phone" -> phone; case "category" -> category; case "address" -> address; case "locality" -> locality; default -> description; })).collect(java.util.stream.Collectors.joining(", ")), LocalDateTime.now());
        return ResponseEntity.ok(AdminSellerResponse.from(saved));
    }

    @GetMapping("/delivery")
    @Operation(summary = "Get all delivery partners from the database")
    public ResponseEntity<List<AdminDeliveryAgentResponse>> getAllDeliveryAgents() {
        return ResponseEntity.ok(deliveryAgentRepository.findAll().stream().map(AdminDeliveryAgentResponse::from).toList());
    }

    @GetMapping("/analytics/demand-trends")
    @Operation(summary = "Get admin analytics derived from current database records")
    @Transactional(readOnly = true)
    public ResponseEntity<AdminAnalyticsResponse> getDemandAnalytics() {
        List<SellerEntity> sellers = sellerRepository.findAll();
        List<OrderEntity> orders = orderRepository.findAll();
        Map<String, Long> productCounts = new HashMap<>();
        productRepository.findAll().forEach(p -> productCounts.merge(p.getCategory(), 1L, Long::sum));

        Map<String, Long> orderCounts = new HashMap<>();
        Map<String, BigDecimal> revenue = new HashMap<>();
        Map<String, Long> localitySellers = new HashMap<>();
        Map<String, Long> localityProducts = new HashMap<>();
        Map<String, Long> localityOrders = new HashMap<>();

        sellers.forEach(s -> localitySellers.merge(s.getLocality(), 1L, Long::sum));
        productRepository.findAll().forEach(p -> localityProducts.merge(p.getSeller().getLocality(), 1L, Long::sum));
        BigDecimal totalGmv = BigDecimal.ZERO;
        for (OrderEntity order : orders) {
            String category = order.getSeller().getCategory();
            orderCounts.merge(category, 1L, Long::sum);
            BigDecimal amount = order.getTotalAmount() == null ? BigDecimal.ZERO : order.getTotalAmount();
            revenue.merge(category, amount, BigDecimal::add);
            totalGmv = totalGmv.add(amount);
            localityOrders.merge(order.getDeliveryLocality(), 1L, Long::sum);
        }

        List<AdminAnalyticsResponse.CategoryMetric> categories = productCounts.entrySet().stream()
                .map(e -> new AdminAnalyticsResponse.CategoryMetric(e.getKey(), e.getValue(),
                        orderCounts.getOrDefault(e.getKey(), 0L), revenue.getOrDefault(e.getKey(), BigDecimal.ZERO)))
                .sorted((a, b) -> Long.compare(b.productCount(), a.productCount()))
                .toList();
        List<AdminAnalyticsResponse.LocalityMetric> localities = localitySellers.keySet().stream()
                .map(l -> new AdminAnalyticsResponse.LocalityMetric(l, localitySellers.getOrDefault(l, 0L),
                        localityProducts.getOrDefault(l, 0L), localityOrders.getOrDefault(l, 0L)))
                .sorted((a, b) -> Long.compare(b.productCount(), a.productCount()))
                .toList();

        return ResponseEntity.ok(new AdminAnalyticsResponse(
                sellers.size(),
                sellers.stream().filter(s -> "APPROVED".equalsIgnoreCase(s.getStatus())).count(),
                productRepository.count(),
                orders.size(),
                totalGmv,
                userRepository.findByRoleIgnoreCaseOrderByCreatedAtDesc("BUYER").size(),
                deliveryAgentRepository.findByStatus("ACTIVE").size(),
                categories,
                localities));
    }

    @GetMapping("/analytics/search-trends")
    @Operation(summary = "Get top database-backed buyer search trends")
    public ResponseEntity<List<AdminSearchTrendResponse>> getSearchTrends() {
        LocalDateTime since = LocalDateTime.now().minusDays(30);
        List<AdminSearchTrendResponse> trends = searchTrendRepository.findTopSearchesSince(since, PageRequest.of(0, 20))
                .stream()
                .map(metric -> new AdminSearchTrendResponse(metric.getQuery(), metric.getSearchCount()))
                .toList();
        return ResponseEntity.ok(trends);
    }

    @GetMapping("/sellers/pending")
    @Operation(summary = "Get list of newly registered sellers waiting for Admin Approval")
    public ResponseEntity<List<AdminSellerResponse>> getPendingSellers() {
        return ResponseEntity.ok(sellerRepository.findByStatusNormalized("PENDING").stream().map(AdminSellerResponse::from).toList());
    }

    @PostMapping("/sellers/{sellerId}/approve")
    @Operation(summary = "Admin approves Kurali store to publish inventory & start selling")
    public ResponseEntity<AdminSellerResponse> approveSeller(@PathVariable String sellerId) {
        return sellerRepository.findById(sellerId).map(seller -> {
            List<com.kuraliupdates.bazaar.entity.SellerDocumentEntity> documents =
                    sellerDocumentRepository.findBySellerIdOrderByUploadedAtDesc(sellerId);
            boolean shopPhotoVerified = documents.stream().anyMatch(d ->
                    "SHOP_FRONT_PHOTO".equals(d.getDocumentType()) && "VERIFIED".equals(d.getVerificationStatus()));
            if (!shopPhotoVerified) {
                throw new com.kuraliupdates.bazaar.exception.ApiException(
                        org.springframework.http.HttpStatus.CONFLICT,
                        "Verify the shop-front photo before approving this seller");
            }
            if (seller.getGstNumber() != null && !seller.getGstNumber().isBlank()) {
                boolean gstVerified = documents.stream().anyMatch(d ->
                        "GST_CERTIFICATE".equals(d.getDocumentType()) && "VERIFIED".equals(d.getVerificationStatus()));
                if (!gstVerified) throw new com.kuraliupdates.bazaar.exception.ApiException(
                        org.springframework.http.HttpStatus.CONFLICT, "Verify the GST certificate before approving this seller");
                seller.setGstVerificationStatus("VERIFIED");
            }
            String category = seller.getCategory() == null ? "" : seller.getCategory().toLowerCase(Locale.ROOT);
            boolean foodBusiness = category.contains("grocery") || category.contains("food")
                    || category.contains("bakery") || category.contains("restaurant")
                    || category.contains("dairy") || category.contains("meat");
            if (foodBusiness) {
                boolean fssaiVerified = documents.stream().anyMatch(d ->
                        "FSSAI_CERTIFICATE".equals(d.getDocumentType()) && "VERIFIED".equals(d.getVerificationStatus()));
                if (!fssaiVerified) throw new com.kuraliupdates.bazaar.exception.ApiException(
                        org.springframework.http.HttpStatus.CONFLICT, "Verify the FSSAI certificate before approving this food seller");
                seller.setFssaiVerificationStatus("VERIFIED");
            }
            seller.setStatus("APPROVED");
            seller.setApprovedAt(LocalDateTime.now());
            return ResponseEntity.ok(AdminSellerResponse.from(sellerRepository.save(seller)));
        }).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/sellers/{sellerId}/reject")
    @Operation(summary = "Admin rejects Kurali store registration")
    public ResponseEntity<AdminSellerResponse> rejectSeller(@PathVariable String sellerId) {
        return sellerRepository.findById(sellerId).map(seller -> {
            seller.setStatus("REJECTED");
            return ResponseEntity.ok(AdminSellerResponse.from(sellerRepository.save(seller)));
        }).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/delivery/pending")
    @Operation(summary = "Get delivery partners waiting for Admin Approval")
    public ResponseEntity<List<AdminDeliveryAgentResponse>> getPendingDeliveryAgents() {
        return ResponseEntity.ok(deliveryAgentRepository.findByStatus("PENDING").stream().map(AdminDeliveryAgentResponse::from).toList());
    }

    @PostMapping("/delivery/{agentId}/approve")
    @Operation(summary = "Admin approves Kurali Express delivery partner")
    public ResponseEntity<AdminDeliveryAgentResponse> approveDeliveryAgent(@PathVariable String agentId) {
        return deliveryAgentRepository.findById(agentId).map(agent -> {
            agent.setStatus("ACTIVE");
            return ResponseEntity.ok(AdminDeliveryAgentResponse.from(deliveryAgentRepository.save(agent)));
        }).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/delivery/{agentId}/reject")
    @Operation(summary = "Admin rejects Kurali Express delivery partner")
    public ResponseEntity<AdminDeliveryAgentResponse> rejectDeliveryAgent(@PathVariable String agentId) {
        return deliveryAgentRepository.findById(agentId).map(agent -> {
            agent.setStatus("REJECTED");
            return ResponseEntity.ok(AdminDeliveryAgentResponse.from(deliveryAgentRepository.save(agent)));
        }).orElse(ResponseEntity.notFound().build());
    }


    @GetMapping("/daily-help/helpers")
    @Operation(summary = "Get all Daily Help professionals/helpers for admin")
    public ResponseEntity<List<DailyHelpProfessionalResponse>> getDailyHelpHelpers() {
        return ResponseEntity.ok(dailyHelpProfessionalRepository.findAll().stream()
                .map(DailyHelpProfessionalResponse::from)
                .toList());
    }


    @PostMapping("/daily-help/helpers/{professionalId}/verification")
    @Operation(summary = "Approve or revoke a Daily Help professional's verification")
    public ResponseEntity<DailyHelpProfessionalResponse> updateDailyHelpProfessionalVerification(
            @PathVariable String professionalId,
            @RequestParam boolean verified) {
        return ResponseEntity.ok(dailyHelpService.updateProfessionalVerification(professionalId, verified));
    }

    @PostMapping("/daily-help/helpers/{professionalId}/availability")
    @Operation(summary = "Set a Daily Help professional's availability from the admin desk")
    public ResponseEntity<DailyHelpProfessionalResponse> updateDailyHelpProfessionalAvailability(
            @PathVariable String professionalId,
            @jakarta.validation.Valid @RequestBody com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpProfessionalAvailabilityRequest request) {
        return ResponseEntity.ok(dailyHelpService.updateProfessionalAvailability(professionalId, request));
    }


    @GetMapping("/daily-help/configuration")
    @Operation(summary = "Read Daily Help booking configuration")
    public ResponseEntity<Map<String, Object>> getDailyHelpConfiguration() {
        return ResponseEntity.ok(dailyHelpConfigurationService.getConfiguration());
    }

    @PutMapping("/daily-help/configuration")
    @Operation(summary = "Update Daily Help booking configuration")
    public ResponseEntity<Map<String, Object>> updateDailyHelpConfiguration(
            @RequestBody Map<String, Object> payload) {
        return ResponseEntity.ok(dailyHelpConfigurationService.updateConfiguration(payload));
    }

    @GetMapping("/returns/policies")
    @Operation(summary = "List root-admin configurable item return policies")
    public ResponseEntity<List<Map<String,Object>>> getReturnPolicies() {
        requireRootAdmin();
        return ResponseEntity.ok(returnPolicyService.list());
    }

    @PutMapping("/returns/policies")
    @Operation(summary = "Create or update a category return policy")
    public ResponseEntity<Map<String,Object>> updateReturnPolicy(@RequestBody Map<String,Object> payload) {
        com.kuraliupdates.bazaar.entity.UserEntity actor = requireRootAdmin();
        return ResponseEntity.ok(returnPolicyService.update(payload, actor.getUserId()));
    }

    private com.kuraliupdates.bazaar.entity.UserEntity requireRootAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication == null ? null : authentication.getPrincipal();
        if (!(principal instanceof com.kuraliupdates.bazaar.entity.UserEntity actor) || !Integer.valueOf(1).equals(actor.getIsAdmin()))
            throw new com.kuraliupdates.bazaar.exception.ApiException(org.springframework.http.HttpStatus.FORBIDDEN, "Root administrator access is required");
        return actor;
    }

    private String currentActorEmail() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null ? "" : authentication.getName();
    }

    @GetMapping("/daily-help/services")
    @Operation(summary = "Get all Daily Help services for admin management")
    public ResponseEntity<List<DailyHelpServiceAdminResponse>> getDailyHelpServices() {
        return ResponseEntity.ok(dailyHelpService.getAllServicesForAdmin());
    }

    @PostMapping("/daily-help/services")
    @Operation(summary = "Create a Daily Help service")
    public ResponseEntity<DailyHelpServiceAdminResponse> createDailyHelpService(
            @jakarta.validation.Valid @RequestBody DailyHelpServiceAdminRequest request) {
        return ResponseEntity.ok(dailyHelpService.createService(request));
    }

    @PutMapping("/daily-help/services/{serviceId}")
    @Operation(summary = "Update a Daily Help service and its hourly rate")
    public ResponseEntity<DailyHelpServiceAdminResponse> updateDailyHelpService(
            @PathVariable String serviceId,
            @jakarta.validation.Valid @RequestBody DailyHelpServiceAdminRequest request) {
        return ResponseEntity.ok(dailyHelpService.updateService(serviceId, request));
    }



    /**
     * Unified account directory for root-admin support. Role profiles remain
     * separate records, but account status applies to the linked identity and
     * invalidates its existing sessions immediately.
     */
    @GetMapping("/accounts")
    public ResponseEntity<List<Map<String, Object>>> getAccountDirectory(
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(adminAccountManagementService.getAccountDirectory(search));
    }

    @PatchMapping("/buyers/{userId}")
    @Operation(summary = "Update buyer contact and address details from the admin console")
    public ResponseEntity<Map<String, Object>> updateBuyerDetails(
            @PathVariable String userId, @RequestBody Map<String, String> request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication == null ? null : authentication.getPrincipal();
        com.kuraliupdates.bazaar.entity.UserEntity actor =
                principal instanceof com.kuraliupdates.bazaar.entity.UserEntity u ? u : null;
        var result = adminAccountManagementService.updateBuyerDetails(userId, request, actor);
        return ResponseEntity.status(result.status()).body(result.body());
    }

    @PostMapping("/accounts/{userId}/status")
    public ResponseEntity<Map<String, Object>> updateAccountStatus(
            @PathVariable String userId, @RequestBody Map<String, String> request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication == null ? null : authentication.getPrincipal();
        com.kuraliupdates.bazaar.entity.UserEntity actor =
                principal instanceof com.kuraliupdates.bazaar.entity.UserEntity u ? u : null;
        var result = adminAccountManagementService.updateAccountStatus(userId, request, actor);
        return ResponseEntity.status(result.status()).body(result.body());
    }

    @PostMapping("/accounts/{userId}/revoke-sessions")
    public ResponseEntity<Map<String, Object>> revokeAccountSessions(@PathVariable String userId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication == null ? null : authentication.getPrincipal();
        com.kuraliupdates.bazaar.entity.UserEntity actor =
                principal instanceof com.kuraliupdates.bazaar.entity.UserEntity u ? u : null;
        var result = adminAccountManagementService.revokeAccountSessions(userId, actor);
        return ResponseEntity.status(result.status()).body(result.body());
    }

    @GetMapping("/accounts/{userId}/audit")
    public ResponseEntity<List<Map<String, Object>>> getAccountAudit(@PathVariable String userId) {
        var result = adminAccountManagementService.getAccountAudit(userId);
        return ResponseEntity.status(result.status()).body(result.body());
    }

    @GetMapping("/delivery/configuration")
    @Operation(summary = "Read multi-seller delivery configuration")
    public ResponseEntity<Map<String, Object>> getDeliveryConfiguration() {
        return ResponseEntity.ok(deliveryConfigurationService.getAdminConfiguration());
    }

    @PutMapping("/delivery/configuration")
    @Operation(summary = "Update multi-seller delivery configuration")
    public ResponseEntity<Map<String, Object>> updateDeliveryConfiguration(
            @RequestBody Map<String, Object> payload) {
        return ResponseEntity.ok(deliveryConfigurationService.updateAdminConfiguration(payload));
    }

    @PostMapping("/sellers/{sellerId}/location")
    @Operation(summary = "Set and verify seller store coordinates")
    public ResponseEntity<Map<String, Object>> verifySellerLocation(
            @PathVariable String sellerId, @RequestBody Map<String, Object> payload) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication == null ? null : authentication.getPrincipal();
        com.kuraliupdates.bazaar.entity.UserEntity actor =
                principal instanceof com.kuraliupdates.bazaar.entity.UserEntity user ? user : null;
        return ResponseEntity.ok(adminSellerLocationReviewService.verifySellerLocation(sellerId, payload, actor));
    }


}
