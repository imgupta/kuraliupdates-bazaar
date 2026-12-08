package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.SellerDocumentEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import com.kuraliupdates.bazaar.repository.SellerDocumentRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminSellerOperationsServiceTest {
    @Mock private SellerRepository sellerRepository;
    @Mock private SellerDocumentRepository sellerDocumentRepository;
    @Mock private DeliveryAgentRepository deliveryAgentRepository;
    @Mock private UserRepository userRepository;
    @Mock private JdbcTemplate jdbcTemplate;
    @InjectMocks private AdminSellerOperationsService service;

    @Test
    void sellerProfileUpdateRequiresRootAdminAndWritesAudit() {
        SellerEntity seller = seller();
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller));
        when(sellerRepository.save(seller)).thenReturn(seller);
        var error = assertThrows(ApiException.class,
                () -> service.updateSellerProfile("SELLER-1", Map.of(), UserEntity.builder().isAdmin(0).build()));
        assertEquals(403, error.getStatus().value());
        verifyNoInteractions(jdbcTemplate);

        var updated = service.updateSellerProfile("SELLER-1", Map.of("storeName", "New Store"), admin());
        assertEquals("New Store", seller.getStoreName());
        assertNotNull(updated);
        verify(sellerRepository).save(seller);
        verify(jdbcTemplate).update(startsWith("INSERT INTO ADMIN_ACCOUNT_AUDIT"),
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void sellerProfileRejectsInvalidFieldsWithoutPersistence() {
        SellerEntity seller = seller();
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller));
        ApiException error = assertThrows(ApiException.class,
                () -> service.updateSellerProfile("SELLER-1", Map.of("storeName", " "), admin()));
        assertEquals(400, error.getStatus().value());
        verify(sellerRepository, never()).save(any());
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void sellerApprovalRequiresVerifiedShopFrontPhoto() {
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller()));
        when(sellerDocumentRepository.findBySellerIdOrderByUploadedAtDesc("SELLER-1")).thenReturn(List.of());
        ApiException error = assertThrows(ApiException.class, () -> service.approveSeller("SELLER-1"));
        assertEquals(409, error.getStatus().value());
        assertEquals("Verify the shop-front photo before approving this seller", error.getMessage());
        verify(sellerRepository, never()).save(any());
    }

    @Test
    void sellerRejectReturnsEmptyWhenSellerDoesNotExist() {
        when(sellerRepository.findById("missing")).thenReturn(Optional.empty());
        assertTrue(service.rejectSeller("missing").isEmpty());
        verify(sellerRepository, never()).save(any());
    }

    @Test
    void adminDirectoriesReturnTheRepositoryBackedBuyerSellerAndDeliveryProjections() {
        UserEntity buyer = UserEntity.builder().userId("BUYER-1").name("Buyer")
                .email("buyer@example.test").phone("9876500000").role("BUYER").build();
        SellerEntity seller = seller();
        var agent = com.kuraliupdates.bazaar.entity.DeliveryAgentEntity.builder()
                .agentId("AGENT-1").userId("USER-2").fullName("Rider").phone("9876511111")
                .email("rider@example.test").vehicleType("BIKE").vehicleNumber("PB-01")
                .licenseNumber("DL-1").currentLocality("Kurali").status("ACTIVE").build();
        when(userRepository.findByRoleIgnoreCaseOrderByCreatedAtDesc("BUYER")).thenReturn(List.of(buyer));
        when(sellerRepository.findAll()).thenReturn(List.of(seller));
        when(sellerRepository.findByStatusNormalized("PENDING")).thenReturn(List.of(seller));
        when(deliveryAgentRepository.findAll()).thenReturn(List.of(agent));
        when(deliveryAgentRepository.findByStatus("PENDING")).thenReturn(List.of(agent));

        assertEquals("BUYER-1", service.getBuyers().get(0).userId());
        assertEquals("SELLER-1", service.getAllSellers().get(0).sellerId());
        assertEquals("SELLER-1", service.getPendingSellers().get(0).sellerId());
        assertEquals("AGENT-1", service.getAllDeliveryAgents().get(0).agentId());
        assertEquals("AGENT-1", service.getPendingDeliveryAgents().get(0).agentId());
    }

    @Test
    void sellerApprovalRequiresVerifiedFoodComplianceDocumentsBeforePublishing() {
        SellerEntity foodSeller = seller();
        foodSeller.setCategory("grocery");
        var shopPhoto = SellerDocumentEntity.builder().documentType("SHOP_FRONT_PHOTO")
                .verificationStatus("VERIFIED").build();
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(foodSeller));
        when(sellerDocumentRepository.findBySellerIdOrderByUploadedAtDesc("SELLER-1"))
                .thenReturn(List.of(shopPhoto));

        ApiException error = assertThrows(ApiException.class, () -> service.approveSeller("SELLER-1"));

        assertEquals(409, error.getStatus().value());
        assertEquals("Verify the FSSAI certificate before approving this food seller", error.getMessage());
        verify(sellerRepository, never()).save(any());
    }

    @Test
    void verifiedShopFrontAllowsNonFoodSellerApprovalAndDeliveryReviewChangesStatus() {
        SellerEntity seller = seller();
        seller.setCategory("general");
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller));
        when(sellerDocumentRepository.findBySellerIdOrderByUploadedAtDesc("SELLER-1"))
                .thenReturn(List.of(SellerDocumentEntity.builder().documentType("SHOP_FRONT_PHOTO")
                        .verificationStatus("VERIFIED").build()));
        when(sellerRepository.save(seller)).thenReturn(seller);

        var approved = service.approveSeller("SELLER-1");

        assertTrue(approved.isPresent());
        assertEquals("APPROVED", seller.getStatus());
        assertNotNull(seller.getApprovedAt());

        var agent = com.kuraliupdates.bazaar.entity.DeliveryAgentEntity.builder()
                .agentId("AGENT-1").userId("USER-2").fullName("Rider").phone("9876511111")
                .email("rider@example.test").vehicleType("BIKE").vehicleNumber("PB-01")
                .licenseNumber("DL-1").currentLocality("Kurali").status("PENDING").build();
        when(deliveryAgentRepository.findById("AGENT-1")).thenReturn(Optional.of(agent));
        when(deliveryAgentRepository.save(agent)).thenReturn(agent);

        assertEquals("ACTIVE", service.approveDeliveryAgent("AGENT-1").orElseThrow().status());
        assertEquals("ACTIVE", agent.getStatus());
        agent.setStatus("PENDING");
        assertEquals("REJECTED", service.rejectDeliveryAgent("AGENT-1").orElseThrow().status());
        assertEquals("REJECTED", agent.getStatus());
        verify(deliveryAgentRepository, times(2)).save(agent);
    }

    private static SellerEntity seller() {
        return SellerEntity.builder().sellerId("SELLER-1").userId("USER-1").storeName("Store")
                .ownerName("Owner").email("seller@example.test").phone("9876543210")
                .category("general").address("Main Road").locality("Kurali").status("PENDING")
                .description("Description").build();
    }

    private static UserEntity admin() {
        return UserEntity.builder().userId("ADMIN-1").email("admin@example.test").isAdmin(1).build();
    }
}
