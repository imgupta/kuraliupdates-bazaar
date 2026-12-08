package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.admin.AdminBuyerResponse;
import com.kuraliupdates.bazaar.dto.admin.AdminDeliveryAgentResponse;
import com.kuraliupdates.bazaar.dto.admin.AdminSellerResponse;
import com.kuraliupdates.bazaar.entity.DeliveryAgentEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import com.kuraliupdates.bazaar.repository.SellerDocumentRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminSellerOperationsService {
    private final SellerRepository sellerRepository;
    private final SellerDocumentRepository sellerDocumentRepository;
    private final DeliveryAgentRepository deliveryAgentRepository;
    private final UserRepository userRepository;
    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public List<AdminBuyerResponse> getBuyers() {
        return userRepository.findByRoleIgnoreCaseOrderByCreatedAtDesc("BUYER").stream()
                .map(user -> new AdminBuyerResponse(user.getUserId(), user.getName(), user.getEmail(),
                        user.getPhone(), user.getLocality(), user.getAddress(), user.getFormattedAddress(),
                        user.getIsVerified(), user.getCreatedAt(), user.getLastLogin()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminSellerResponse> getAllSellers() {
        return sellerRepository.findAll().stream().map(AdminSellerResponse::from).toList();
    }

    @Transactional
    public AdminSellerResponse updateSellerProfile(String sellerId, Map<String, String> request, UserEntity actor) {
        requireRootAdmin(actor);
        SellerEntity seller = sellerRepository.findById(sellerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Seller not found"));
        String storeName = request.getOrDefault("storeName", seller.getStoreName()).trim();
        String ownerName = request.getOrDefault("ownerName", seller.getOwnerName()).trim();
        String phone = request.getOrDefault("phone", seller.getPhone()).replaceAll("\\D", "");
        String category = request.getOrDefault("category", seller.getCategory()).trim();
        String address = request.getOrDefault("address", seller.getAddress()).trim();
        String locality = request.getOrDefault("locality", seller.getLocality()).trim();
        String description = request.getOrDefault("description", seller.getDescription() == null ? "" : seller.getDescription()).trim();
        if (storeName.isBlank() || storeName.length() > 255 || ownerName.isBlank() || ownerName.length() > 150
                || category.isBlank() || category.length() > 100 || phone.length() < 10 || phone.length() > 15
                || address.isBlank() || address.length() > 500 || locality.isBlank() || locality.length() > 150
                || description.length() > 4000) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Check required seller fields and maximum lengths");
        }
        Map<String, String> before = new LinkedHashMap<>();
        before.put("storeName", seller.getStoreName());
        before.put("ownerName", seller.getOwnerName());
        before.put("phone", seller.getPhone());
        before.put("category", seller.getCategory());
        before.put("address", seller.getAddress());
        before.put("locality", seller.getLocality());
        before.put("description", seller.getDescription() == null ? "" : seller.getDescription());
        seller.setStoreName(storeName);
        seller.setOwnerName(ownerName);
        seller.setPhone(phone);
        seller.setCategory(category);
        seller.setAddress(address);
        seller.setLocality(locality);
        seller.setDescription(description);
        SellerEntity saved = sellerRepository.save(seller);
        String changedFields = before.keySet().stream()
                .filter(key -> !java.util.Objects.equals(before.get(key), switch (key) {
                    case "storeName" -> storeName;
                    case "ownerName" -> ownerName;
                    case "phone" -> phone;
                    case "category" -> category;
                    case "address" -> address;
                    case "locality" -> locality;
                    default -> description;
                }))
                .collect(Collectors.joining(", "));
        jdbcTemplate.update("INSERT INTO ADMIN_ACCOUNT_AUDIT (AUDIT_ID,ACTOR_USER_ID,ACTOR_EMAIL,TARGET_USER_ID,TARGET_EMAIL,ACTION,PREVIOUS_STATUS,NEW_STATUS,REASON,OCCURRED_AT) VALUES (?,?,?,?,?,?,?,?,?,?)",
                UUID.randomUUID().toString(), actor.getUserId(), actor.getEmail(), seller.getUserId(),
                seller.getEmail(), "SELLER_PROFILE_UPDATE", seller.getStatus(), seller.getStatus(),
                "Seller profile fields updated: " + changedFields, LocalDateTime.now());
        return AdminSellerResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<AdminSellerResponse> getPendingSellers() {
        return sellerRepository.findByStatusNormalized("PENDING").stream().map(AdminSellerResponse::from).toList();
    }

    @Transactional
    public Optional<AdminSellerResponse> approveSeller(String sellerId) {
        return sellerRepository.findById(sellerId).map(seller -> {
            List<com.kuraliupdates.bazaar.entity.SellerDocumentEntity> documents =
                    sellerDocumentRepository.findBySellerIdOrderByUploadedAtDesc(sellerId);
            boolean shopPhotoVerified = documents.stream().anyMatch(d ->
                    "SHOP_FRONT_PHOTO".equals(d.getDocumentType()) && "VERIFIED".equals(d.getVerificationStatus()));
            if (!shopPhotoVerified) throw new ApiException(HttpStatus.CONFLICT,
                    "Verify the shop-front photo before approving this seller");
            if (seller.getGstNumber() != null && !seller.getGstNumber().isBlank()) {
                boolean gstVerified = documents.stream().anyMatch(d ->
                        "GST_CERTIFICATE".equals(d.getDocumentType()) && "VERIFIED".equals(d.getVerificationStatus()));
                if (!gstVerified) throw new ApiException(HttpStatus.CONFLICT,
                        "Verify the GST certificate before approving this seller");
                seller.setGstVerificationStatus("VERIFIED");
            }
            String category = seller.getCategory() == null ? "" : seller.getCategory().toLowerCase(Locale.ROOT);
            boolean foodBusiness = category.contains("grocery") || category.contains("food")
                    || category.contains("bakery") || category.contains("restaurant")
                    || category.contains("dairy") || category.contains("meat");
            if (foodBusiness) {
                boolean fssaiVerified = documents.stream().anyMatch(d ->
                        "FSSAI_CERTIFICATE".equals(d.getDocumentType()) && "VERIFIED".equals(d.getVerificationStatus()));
                if (!fssaiVerified) throw new ApiException(HttpStatus.CONFLICT,
                        "Verify the FSSAI certificate before approving this food seller");
                seller.setFssaiVerificationStatus("VERIFIED");
            }
            seller.setStatus("APPROVED");
            seller.setApprovedAt(LocalDateTime.now());
            return AdminSellerResponse.from(sellerRepository.save(seller));
        });
    }

    @Transactional
    public Optional<AdminSellerResponse> rejectSeller(String sellerId) {
        return sellerRepository.findById(sellerId).map(seller -> {
            seller.setStatus("REJECTED");
            return AdminSellerResponse.from(sellerRepository.save(seller));
        });
    }

    @Transactional(readOnly = true)
    public List<AdminDeliveryAgentResponse> getAllDeliveryAgents() {
        return deliveryAgentRepository.findAll().stream().map(AdminDeliveryAgentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminDeliveryAgentResponse> getPendingDeliveryAgents() {
        return deliveryAgentRepository.findByStatus("PENDING").stream().map(AdminDeliveryAgentResponse::from).toList();
    }

    @Transactional
    public Optional<AdminDeliveryAgentResponse> approveDeliveryAgent(String agentId) {
        return deliveryAgentRepository.findById(agentId).map(agent -> {
            agent.setStatus("ACTIVE");
            return AdminDeliveryAgentResponse.from(deliveryAgentRepository.save(agent));
        });
    }

    @Transactional
    public Optional<AdminDeliveryAgentResponse> rejectDeliveryAgent(String agentId) {
        return deliveryAgentRepository.findById(agentId).map(agent -> {
            agent.setStatus("REJECTED");
            return AdminDeliveryAgentResponse.from(deliveryAgentRepository.save(agent));
        });
    }

    private static void requireRootAdmin(UserEntity actor) {
        if (actor == null || !Integer.valueOf(1).equals(actor.getIsAdmin())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Root administrator access is required");
        }
    }
}
