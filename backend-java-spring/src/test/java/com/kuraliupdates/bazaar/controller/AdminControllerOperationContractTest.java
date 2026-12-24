package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.dto.admin.*;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpServiceAdminRequest;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpServiceAdminResponse;
import com.kuraliupdates.bazaar.dto.dailyhelp.DailyHelpProfessionalResponse;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.service.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminControllerOperationContractTest {
    @Mock private DailyHelpService dailyHelpService;
    @Mock private ReturnPolicyService returnPolicyService;
    @Mock private DailyHelpConfigurationService dailyHelpConfigurationService;
    @Mock private DeliveryConfigurationService deliveryConfigurationService;
    @Mock private AdminSellerLocationReviewService locationReviewService;
    @Mock private AdminAccountManagementService accountService;
    @Mock private AdminSellerOperationsService sellerOperationsService;
    @Mock private AdminAnalyticsService analyticsService;
    @InjectMocks private AdminController controller;

    private UserEntity admin;

    @BeforeEach
    void setUp() {
        admin = UserEntity.builder().userId("admin-1").email("admin@example.test")
                .name("Admin").role("ADMIN").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, "credentials",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void adminDirectoriesAndAnalyticsDelegateToTheirDomainServices() {
        when(sellerOperationsService.getBuyers()).thenReturn(List.of());
        when(sellerOperationsService.getAllSellers()).thenReturn(List.of());
        when(sellerOperationsService.getAllDeliveryAgents()).thenReturn(List.of());
        when(sellerOperationsService.getPendingSellers()).thenReturn(List.of());
        when(sellerOperationsService.getPendingDeliveryAgents()).thenReturn(List.of());
        when(analyticsService.getSearchTrends()).thenReturn(List.of());

        assertEquals(HttpStatus.OK, controller.getBuyers().getStatusCode());
        assertEquals(HttpStatus.OK, controller.getAllSellers().getStatusCode());
        assertEquals(HttpStatus.OK, controller.getAllDeliveryAgents().getStatusCode());
        assertEquals(HttpStatus.OK, controller.getPendingSellers().getStatusCode());
        assertEquals(HttpStatus.OK, controller.getPendingDeliveryAgents().getStatusCode());
        assertEquals(HttpStatus.OK, controller.getDemandAnalytics().getStatusCode());
        assertEquals(HttpStatus.OK, controller.getSearchTrends().getStatusCode());

        verify(sellerOperationsService).getBuyers();
        verify(sellerOperationsService).getAllSellers();
        verify(sellerOperationsService).getAllDeliveryAgents();
        verify(sellerOperationsService).getPendingSellers();
        verify(sellerOperationsService).getPendingDeliveryAgents();
        verify(analyticsService).getDemandAnalytics();
        verify(analyticsService).getSearchTrends();
    }

    @Test
    void sellerAndDeliveryApprovalCommandsDelegateAndPreserveNotFoundSemantics() {
        when(sellerOperationsService.approveSeller("seller-1")).thenReturn(Optional.empty());
        when(sellerOperationsService.rejectSeller("seller-2")).thenReturn(Optional.empty());
        when(sellerOperationsService.approveDeliveryAgent("agent-1")).thenReturn(Optional.empty());
        when(sellerOperationsService.rejectDeliveryAgent("agent-2")).thenReturn(Optional.empty());

        assertEquals(HttpStatus.NOT_FOUND, controller.approveSeller("seller-1").getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, controller.rejectSeller("seller-2").getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, controller.approveDeliveryAgent("agent-1").getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, controller.rejectDeliveryAgent("agent-2").getStatusCode());

        verify(sellerOperationsService).approveSeller("seller-1");
        verify(sellerOperationsService).rejectSeller("seller-2");
        verify(sellerOperationsService).approveDeliveryAgent("agent-1");
        verify(sellerOperationsService).rejectDeliveryAgent("agent-2");
    }

    @Test
    void adminEditsPassAuthenticatedPrincipalToSellerBuyerAccountAndLocationServices() {
        Map<String,String> sellerPatch = Map.of("name", "Updated shop");
        Map<String,Object> location = Map.of("latitude", 30.83, "longitude", 76.57, "verified", true);
        Map<String,Object> expected = Map.of("success", true);
        when(accountService.updateBuyerDetails("buyer-1", Map.of("phone", "9876500000"), admin))
                .thenReturn(new AdminAccountManagementService.OperationResult<>(200, expected));
        when(accountService.updateAccountStatus("buyer-1", Map.of("status", "SUSPENDED", "reason", "Risk review"), admin))
                .thenReturn(new AdminAccountManagementService.OperationResult<>(200, expected));
        when(accountService.revokeAccountSessions("buyer-1", admin))
                .thenReturn(new AdminAccountManagementService.OperationResult<>(200, expected));
        when(locationReviewService.verifySellerLocation("seller-1", location, admin)).thenReturn(expected);

        controller.updateSellerProfile("seller-1", sellerPatch);
        assertEquals(HttpStatus.OK, controller.updateBuyerDetails("buyer-1", Map.of("phone", "9876500000")).getStatusCode());
        assertEquals(HttpStatus.OK, controller.updateAccountStatus("buyer-1",
                Map.of("status", "SUSPENDED", "reason", "Risk review")).getStatusCode());
        assertEquals(HttpStatus.OK, controller.revokeAccountSessions("buyer-1").getStatusCode());
        assertSame(expected, controller.verifySellerLocation("seller-1", location).getBody());

        verify(sellerOperationsService).updateSellerProfile("seller-1", sellerPatch, admin);
        verify(accountService).updateBuyerDetails("buyer-1", Map.of("phone", "9876500000"), admin);
        verify(accountService).updateAccountStatus("buyer-1",
                Map.of("status", "SUSPENDED", "reason", "Risk review"), admin);
        verify(accountService).revokeAccountSessions("buyer-1", admin);
        verify(locationReviewService).verifySellerLocation("seller-1", location, admin);
    }

    @Test
    void accountDirectoryAuditAndDeliveryConfigurationUseTheirDedicatedServices() {
        Map<String,Object> config = Map.of("maxSellersPerBatch", 3);
        List<Map<String,Object>> audit = List.of(Map.of("action", "ACCOUNT_SUSPENDED"));
        when(accountService.getAccountDirectory("buyer@example.test")).thenReturn(List.of());
        when(accountService.getAccountAudit("buyer-1"))
                .thenReturn(new AdminAccountManagementService.OperationResult<>(200, audit));
        when(deliveryConfigurationService.getAdminConfiguration()).thenReturn(config);
        when(deliveryConfigurationService.updateAdminConfiguration(config)).thenReturn(config);

        assertEquals(HttpStatus.OK, controller.getAccountDirectory("buyer@example.test").getStatusCode());
        assertEquals(HttpStatus.OK, controller.getAccountAudit("buyer-1").getStatusCode());
        assertEquals(HttpStatus.OK, controller.getDeliveryConfiguration().getStatusCode());
        assertEquals(HttpStatus.OK, controller.updateDeliveryConfiguration(config).getStatusCode());

        verify(accountService).getAccountDirectory("buyer@example.test");
        verify(accountService).getAccountAudit("buyer-1");
        verify(deliveryConfigurationService).getAdminConfiguration();
        verify(deliveryConfigurationService).updateAdminConfiguration(config);
    }
}
