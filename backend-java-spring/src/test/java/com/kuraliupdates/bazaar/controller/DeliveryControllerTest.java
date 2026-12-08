package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.DeliveryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeliveryControllerTest {
    @Mock
    private DeliveryService deliveryService;

    @InjectMocks
    private DeliveryController controller;

    @Test
    void everyProtectedDeliveryEndpointRejectsMissingAuthenticationBeforeServiceAccess() {
        assertUnauthorized(() -> controller.currentAgent(null));
        assertUnauthorized(() -> controller.updateAvailability(Map.of("available", true), null));
        assertUnauthorized(() -> controller.getAvailableJobs(null));
        assertUnauthorized(() -> controller.getMyAssignedJobs(null));
        assertUnauthorized(() -> controller.claimJob("ORD-1", "AGENT-1", null));
        assertUnauthorized(() -> controller.claimCheckoutGroup("CHK-1", "AGENT-1", null));
        assertUnauthorized(() -> controller.confirmSellerPickup("ORD-1", null));
        assertUnauthorized(() -> controller.resendDeliveryOtp("ORD-1", null));
        assertUnauthorized(() -> controller.verifyDeliveryOtp("ORD-1", Map.of("otp", "1234"), null));

        verifyNoInteractions(deliveryService);
    }

    @Test
    void currentAgentAvailabilityAndRouteUseAuthenticatedDeliveryUser() {
        UserEntity user = rider();
        Authentication auth = deliveryAuthentication(user);
        com.kuraliupdates.bazaar.entity.DeliveryAgentEntity agent =
                mock(com.kuraliupdates.bazaar.entity.DeliveryAgentEntity.class);
        when(deliveryService.currentAgent(user)).thenReturn(agent);
        when(deliveryService.updateAvailability(user, true)).thenReturn(agent);
        when(deliveryService.currentRoute(user)).thenReturn(Map.of("stops", List.of()));

        assertEquals(agent, controller.currentAgent(auth).getBody());
        assertEquals(agent, controller.updateAvailability(Map.of("available", true), auth).getBody());
        assertTrue(((List<?>) controller.getCurrentRoute(auth).getBody().get("stops")).isEmpty());
        assertThrows(ApiException.class, () -> controller.updateAvailability(Map.of(), auth));
        verify(deliveryService).currentAgent(user);
        verify(deliveryService).updateAvailability(user, true);
        verify(deliveryService).currentRoute(user);
    }

    @Test
    void deliveryOtpResendAndVerificationPassAuthenticatedUserAndNeverReturnOtpFromResend() {
        UserEntity user = rider();
        Authentication auth = deliveryAuthentication(user);
        when(deliveryService.resendDeliveryOtp("ORD-1", user))
                .thenReturn(Map.of("success", true, "message", "OTP sent"));
        when(deliveryService.verifyDeliveryOtp("ORD-1", "0042", user))
                .thenReturn(Map.of("success", true, "status", "DELIVERED"));

        var resend = controller.resendDeliveryOtp("ORD-1", auth);
        var verify = controller.verifyDeliveryOtp("ORD-1", Map.of("otp", "0042"), auth);

        assertFalse(resend.getBody().containsKey("otp"));
        assertEquals("DELIVERED", verify.getBody().get("status"));
        verify(deliveryService).resendDeliveryOtp("ORD-1", user);
        verify(deliveryService).verifyDeliveryOtp("ORD-1", "0042", user);
    }

    @Test
    void nonUserPrincipalCannotClaimOrVerifyDeliveryOtp() {
        Authentication authentication = new UsernamePasswordAuthenticationToken("rider@example.com", "token");

        ApiException claimError = assertThrows(ApiException.class,
                () -> controller.claimJob("ORD-1", "AGENT-1", authentication));
        ApiException otpError = assertThrows(ApiException.class,
                () -> controller.verifyDeliveryOtp("ORD-1", Map.of("otp", "1234"), authentication));

        assertEquals(HttpStatus.UNAUTHORIZED, claimError.getStatus());
        assertEquals(HttpStatus.UNAUTHORIZED, otpError.getStatus());
        verifyNoInteractions(deliveryService);
    }

    @Test
    void malformedDeliveryOtpPayloadIsRejectedBeforeServiceAccess() {
        UserEntity user = rider();
        Authentication authentication = deliveryAuthentication(user);

        ApiException nullPayload = assertThrows(ApiException.class,
                () -> controller.verifyDeliveryOtp("ORD-1", null, authentication));
        ApiException missingOtp = assertThrows(ApiException.class,
                () -> controller.verifyDeliveryOtp("ORD-1", Map.of(), authentication));
        ApiException malformedOtp = assertThrows(ApiException.class,
                () -> controller.verifyDeliveryOtp("ORD-1", Map.of("otp", "12x4"), authentication));

        assertEquals(HttpStatus.BAD_REQUEST, nullPayload.getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, missingOtp.getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, malformedOtp.getStatus());
        verifyNoInteractions(deliveryService);
    }

    @Test
    void authenticatedPrincipalIsPassedToClaimAndClientAgentIdIsOnlyAServiceInput() {
        UserEntity user = rider();
        Authentication authentication = deliveryAuthentication(user);
        when(deliveryService.claim("ORD-1", "AGENT-OTHER", user))
                .thenReturn(OrderEntity.builder().orderId("ORD-1").build());

        var response = controller.claimJob("ORD-1", "AGENT-OTHER", authentication);

        assertEquals("ORD-1", response.getBody().orderId());
        verify(deliveryService).claim("ORD-1", "AGENT-OTHER", user);
        verifyNoMoreInteractions(deliveryService);
    }

    @Test
    void authenticatedPrincipalIsPassedToCombinedCheckoutClaim() {
        UserEntity user = rider();
        Authentication authentication = deliveryAuthentication(user);
        when(deliveryService.claimCheckoutGroup("CHK-1", "AGENT-1", user))
                .thenReturn(List.of(OrderEntity.builder().orderId("ORD-1").build()));

        var response = controller.claimCheckoutGroup("CHK-1", "AGENT-1", authentication);

        assertEquals(1, response.getBody().size());
        assertEquals("ORD-1", response.getBody().get(0).orderId());
        verify(deliveryService).claimCheckoutGroup("CHK-1", "AGENT-1", user);
        verifyNoMoreInteractions(deliveryService);
    }



    @Test
    void availableJobsUseLocalityOnlyPreviewUntilClaim() {
        UserEntity user = rider();
        Authentication authentication = deliveryAuthentication(user);
        OrderEntity order = OrderEntity.builder().orderId("ORD-PREVIEW")
                .buyerName("Buyer Name").buyerPhone("Buyer Phone")
                .deliveryAddress("Exact Buyer Address").deliveryLocality("Kurali")
                .status("READY_FOR_PICKUP").build();
        when(deliveryService.availableJobs(user)).thenReturn(List.of(order));

        var response = controller.getAvailableJobs(authentication);

        assertEquals("ORD-PREVIEW", response.getBody().get(0).orderId());
        assertEquals("Kurali", response.getBody().get(0).deliveryLocality());
        verify(deliveryService).availableJobs(user);
        verifyNoMoreInteractions(deliveryService);
    }

    @Test
    void assignedJobsReturnBuyerContactOnlyForTheAuthenticatedRider() {
        UserEntity user = rider();
        Authentication authentication = deliveryAuthentication(user);
        OrderEntity order = OrderEntity.builder().orderId("ORD-ASSIGNED")
                .buyerName("Buyer Name").buyerPhone("Buyer Phone")
                .deliveryAddress("Exact Buyer Address").deliveryLocality("Kurali")
                .status("ASSIGNED_TO_DELIVERY").build();
        when(deliveryService.assignedJobs(user)).thenReturn(List.of(order));

        var response = controller.getMyAssignedJobs(authentication);

        assertEquals("Buyer Phone", response.getBody().get(0).buyerPhone());
        assertEquals("Exact Buyer Address", response.getBody().get(0).deliveryAddress());
        verify(deliveryService).assignedJobs(user);
        verifyNoMoreInteractions(deliveryService);
    }

    @Test
    void malformedUserPrincipalIsRejectedByEveryProtectedDeliveryOperation() {
        Authentication malformed = new UsernamePasswordAuthenticationToken("not-a-user-principal", "token");

        assertUnauthorized(() -> controller.currentAgent(malformed));
        assertUnauthorized(() -> controller.updateAvailability(Map.of("available", true), malformed));
        assertUnauthorized(() -> controller.getAvailableJobs(malformed));
        assertUnauthorized(() -> controller.getMyAssignedJobs(malformed));
        assertUnauthorized(() -> controller.claimJob("ORD-1", "AGENT-1", malformed));
        assertUnauthorized(() -> controller.claimCheckoutGroup("CHK-1", "AGENT-1", malformed));
        assertUnauthorized(() -> controller.confirmSellerPickup("ORD-1", malformed));
        assertUnauthorized(() -> controller.resendDeliveryOtp("ORD-1", malformed));
        assertUnauthorized(() -> controller.verifyDeliveryOtp("ORD-1", Map.of("otp", "1234"), malformed));

        verifyNoInteractions(deliveryService);
    }

    private void assertUnauthorized(org.junit.jupiter.api.function.Executable action) {
        ApiException error = assertThrows(ApiException.class, action);
        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
    }

    private UserEntity rider() {
        return UserEntity.builder()
                .userId("USER-RIDER-1")
                .email("rider@example.com")
                .phone("9876543210")
                .name("Synthetic Rider")
                .role("DELIVERY")
                .build();
    }

    private Authentication deliveryAuthentication(UserEntity user) {
        return new UsernamePasswordAuthenticationToken(user, "token",
                List.of(new SimpleGrantedAuthority("ROLE_DELIVERY")));
    }
}
