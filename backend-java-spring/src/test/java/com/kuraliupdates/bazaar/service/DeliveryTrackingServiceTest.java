package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.DeliveryAgentEntity;
import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.entity.UserSessionEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import com.kuraliupdates.bazaar.repository.UserRepository;
import com.kuraliupdates.bazaar.repository.UserSessionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeliveryTrackingServiceTest {
    @Mock private DeliveryAgentRepository deliveryAgentRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private UserSessionRepository sessionRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private DeliveryTrackingService trackingService;

    @Test
    void locationUpdateRequiresValidDeliverySession() {
        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.updateLocation("AGENT-1", 30.0, 76.5, null));
        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verify(deliveryAgentRepository, never()).save(any());
    }

    @Test
    void locationUpdateRejectsOutOfRangeCoordinates() {
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("token"))).thenReturn(Optional.of(session("user-1")));
        when(userRepository.findById("user-1")).thenReturn(Optional.of(
                UserEntity.builder().userId("user-1").email("rider@example.com").build()));
        when(deliveryAgentRepository.findById("AGENT-1")).thenReturn(Optional.of(
                DeliveryAgentEntity.builder().agentId("AGENT-1").email("rider@example.com").status("ACTIVE").build()));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.updateLocation("AGENT-1", 91.0, 76.5, "token"));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verify(deliveryAgentRepository, never()).save(any());
    }

    @Test
    void locationUpdateRejectsDeliveryProfileThatIsNotApprovedActive() {
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("token"))).thenReturn(Optional.of(session("user-1")));
        when(deliveryAgentRepository.findById("AGENT-1")).thenReturn(Optional.of(
                DeliveryAgentEntity.builder().agentId("AGENT-1").email("rider@example.com")
                        .status("PENDING").build()));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.updateLocation("AGENT-1", 30.0, 76.5, "token"));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verify(deliveryAgentRepository, never()).save(any());
    }

    @Test
    void locationUpdateIsRejectedWhenRiderHasNoActiveDelivery() {
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("idle-token")))
                .thenReturn(Optional.of(session("rider-id")));
        when(deliveryAgentRepository.findById("AGENT-IDLE")).thenReturn(Optional.of(
                DeliveryAgentEntity.builder().agentId("AGENT-IDLE").userId("rider-id")
                        .email("rider@example.com").status("ACTIVE").build()));
        when(orderRepository.findByDeliveryAgent_AgentId("AGENT-IDLE")).thenReturn(java.util.List.of());

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.updateLocation("AGENT-IDLE", 30.0, 76.5, "idle-token"));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verify(deliveryAgentRepository, never()).save(any());
    }

    @Test
    void orderTrackingRejectsUnrelatedSession() {
        when(orderRepository.findById("ORD-1")).thenReturn(Optional.of(
                OrderEntity.builder().orderId("ORD-1").buyerEmail("buyer@example.com").build()));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("token"))).thenReturn(Optional.of(session("user-2")));
        when(userRepository.findById("user-2")).thenReturn(Optional.of(
                UserEntity.builder().userId("user-2").email("other@example.com").build()));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.getOrderTracking("ORD-1", "token"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
    }

    @Test
    void orderOwnerCanSeeDeliveryOtp() {
        when(orderRepository.findById("ORD-2")).thenReturn(Optional.of(
                OrderEntity.builder().orderId("ORD-2").buyerEmail("buyer@example.com")
                        .deliveryOtp("4821").status("OUT_FOR_DELIVERY").build()));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("buyer-token"))).thenReturn(Optional.of(session("buyer-id")));
        when(userRepository.findById("buyer-id")).thenReturn(Optional.of(
                UserEntity.builder().userId("buyer-id").email("buyer@example.com").build()));

        var result = trackingService.getOrderTracking("ORD-2", "buyer-token");

        assertEquals("4821", result.get("deliveryOtp"));
    }

    @Test
    void buyerCannotReadDeliveryOtpBeforeHandoverStage() {
        UserSessionEntity s=session("buyer-id"); s.setActiveRole("BUYER");
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("buyer-stage-token"))).thenReturn(Optional.of(s));
        when(userRepository.findById("buyer-id")).thenReturn(Optional.of(UserEntity.builder().userId("buyer-id").email("buyer@example.com").build()));
        for(String status:java.util.List.of("PLACED","ACCEPTED_BY_SELLER","READY_FOR_PICKUP","ASSIGNED_TO_DELIVERY")){
            String id="ORD-"+status;
            when(orderRepository.findById(id)).thenReturn(Optional.of(OrderEntity.builder().orderId(id).buyerEmail("buyer@example.com").deliveryOtp("4821").status(status).build()));
            assertFalse(trackingService.getOrderTracking(id,"buyer-stage-token").containsKey("deliveryOtp"),"OTP hidden during "+status);
        }
    }

    @Test
    void buyerReceivesDeliveryOtpOnlyAtPickupAndOnTheWayStages() {
        UserSessionEntity s=session("buyer-id"); s.setActiveRole("BUYER");
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("buyer-handover-token"))).thenReturn(Optional.of(s));
        when(userRepository.findById("buyer-id")).thenReturn(Optional.of(UserEntity.builder().userId("buyer-id").email("buyer@example.com").build()));
        for(String status:java.util.List.of("PICKED_UP","OUT_FOR_DELIVERY")){
            String id="ORD-"+status;
            when(orderRepository.findById(id)).thenReturn(Optional.of(OrderEntity.builder().orderId(id).buyerEmail("buyer@example.com").deliveryOtp("4821").status(status).build()));
            assertEquals("4821",trackingService.getOrderTracking(id,"buyer-handover-token").get("deliveryOtp"));
        }
    }

    @Test
    void sellerScopedSessionCannotReadBuyerOrderOrDeliveryOtp() {
        UserSessionEntity sellerSession = session("buyer-id");
        sellerSession.setActiveRole("SELLER");
        when(orderRepository.findById("ORD-SELLER-ROLE")).thenReturn(Optional.of(
                OrderEntity.builder().orderId("ORD-SELLER-ROLE").buyerEmail("buyer@example.com")
                        .deliveryOtp("4821").status("OUT_FOR_DELIVERY").build()));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("seller-token"))).thenReturn(Optional.of(sellerSession));
        when(userRepository.findById("buyer-id")).thenReturn(Optional.of(
                UserEntity.builder().userId("buyer-id").email("buyer@example.com").build()));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.getOrderTracking("ORD-SELLER-ROLE", "seller-token"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
    }

    @Test
    void buyerScopedSessionCannotUpdateOwnedDeliveryProfileLocation() {
        UserSessionEntity buyerSession = session("buyer-id");
        buyerSession.setActiveRole("BUYER");
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("buyer-token"))).thenReturn(Optional.of(buyerSession));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.updateLocation("AGENT-1", 30.0, 76.5, "buyer-token"));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verifyNoInteractions(deliveryAgentRepository);
    }

    @Test
    void unrelatedUserNeverReceivesDeliveryOtp() {
        when(orderRepository.findById("ORD-3")).thenReturn(Optional.of(
                OrderEntity.builder().orderId("ORD-3").buyerEmail("buyer@example.com")
                        .deliveryOtp("4821").status("OUT_FOR_DELIVERY").build()));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("other-token"))).thenReturn(Optional.of(session("other-id")));
        when(userRepository.findById("other-id")).thenReturn(Optional.of(
                UserEntity.builder().userId("other-id").email("other@example.com").build()));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.getOrderTracking("ORD-3", "other-token"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
    }

    @Test
    void deliveryLocationCannotBeUpdatedThroughAnotherRidersSession() {
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("token"))).thenReturn(Optional.of(session("user-1")));
        when(userRepository.findById("user-1")).thenReturn(Optional.of(
                UserEntity.builder().userId("user-1").email("other-rider@example.com").build()));
        when(deliveryAgentRepository.findById("AGENT-1")).thenReturn(Optional.of(
                DeliveryAgentEntity.builder().agentId("AGENT-1").email("rider@example.com")
                        .status("ACTIVE").build()));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.updateLocation("AGENT-1", 30.0, 76.5, "token"));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verify(deliveryAgentRepository, never()).save(any());
    }

    @Test
    void expiredDeliverySessionCannotUpdateLocation() {
        UserSessionEntity expired = session("user-1");
        expired.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("expired-token"))).thenReturn(Optional.of(expired));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.updateLocation("AGENT-1", 30.0, 76.5, "expired-token"));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verify(deliveryAgentRepository, never()).findById(anyString());
        verify(deliveryAgentRepository, never()).save(any());
    }

    @Test
    void assignedRiderCanTrackOwnOrderButDoesNotReceiveBuyerDeliveryOtp() {
        DeliveryAgentEntity assigned = DeliveryAgentEntity.builder()
                .agentId("AGENT-1").userId("rider-id").email("rider@example.com").status("ACTIVE").fullName("Assigned Rider")
                .currentLatitude(new java.math.BigDecimal("30.0"))
                .currentLongitude(new java.math.BigDecimal("76.5")).build();
        OrderEntity order = OrderEntity.builder().orderId("ORD-RIDER-OWN")
                .buyerEmail("buyer@example.com").deliveryOtp("4821")
                .status("PICKED_UP").deliveryAgent(assigned).build();
        when(orderRepository.findById("ORD-RIDER-OWN")).thenReturn(Optional.of(order));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("rider-token"))).thenReturn(Optional.of(session("rider-id")));
        when(userRepository.findById("rider-id")).thenReturn(Optional.of(
                UserEntity.builder().userId("rider-id").email("rider@example.com").build()));

        var result = trackingService.getOrderTracking("ORD-RIDER-OWN", "rider-token");

        assertEquals("ORD-RIDER-OWN", result.get("orderId"));
        assertEquals("AGENT-1", result.get("agentId"));
        assertFalse(result.containsKey("deliveryOtp"));
    }

    @Test
    void differentRiderCannotTrackAnOrderAssignedToAnotherRider() {
        DeliveryAgentEntity assigned = DeliveryAgentEntity.builder()
                .agentId("AGENT-1").userId("assigned-rider-id").email("assigned-rider@example.com")
                .status("ACTIVE").build();
        OrderEntity order = OrderEntity.builder().orderId("ORD-RIDER-OTHER")
                .buyerEmail("buyer@example.com").deliveryAgent(assigned).status("PICKED_UP").build();
        when(orderRepository.findById("ORD-RIDER-OTHER")).thenReturn(Optional.of(order));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("other-rider-token")))
                .thenReturn(Optional.of(session("other-rider-id")));
        when(userRepository.findById("other-rider-id")).thenReturn(Optional.of(
                UserEntity.builder().userId("other-rider-id").email("other-rider@example.com").build()));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.getOrderTracking("ORD-RIDER-OTHER", "other-rider-token"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
    }


    @Test
    void linkedRiderCanTrackUsingStableUserIdEvenWhenEmailDiffers() {
        DeliveryAgentEntity assigned = DeliveryAgentEntity.builder()
                .agentId("AGENT-LINKED").userId("rider-id").email("old-rider@example.com")
                .status("ACTIVE").fullName("Linked Rider").build();
        OrderEntity order = OrderEntity.builder().orderId("ORD-LINKED-RIDER")
                .buyerEmail("buyer@example.com").deliveryAgent(assigned).status("PICKED_UP").build();
        when(orderRepository.findById("ORD-LINKED-RIDER")).thenReturn(Optional.of(order));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("linked-rider-token")))
                .thenReturn(Optional.of(session("rider-id")));
        when(userRepository.findById("rider-id")).thenReturn(Optional.of(
                UserEntity.builder().userId("rider-id").email("new-rider@example.com").build()));

        var result = trackingService.getOrderTracking("ORD-LINKED-RIDER", "linked-rider-token");

        assertEquals("AGENT-LINKED", result.get("agentId"));
    }

    @Test
    void linkedRiderCannotUseMatchingEmailWhenUserIdBelongsToAnotherAccount() {
        DeliveryAgentEntity assigned = DeliveryAgentEntity.builder()
                .agentId("AGENT-LINKED").userId("real-rider-id").email("shared@example.com")
                .status("ACTIVE").build();
        OrderEntity order = OrderEntity.builder().orderId("ORD-LINKED-MISMATCH")
                .buyerEmail("buyer@example.com").deliveryAgent(assigned).status("PICKED_UP").build();
        when(orderRepository.findById("ORD-LINKED-MISMATCH")).thenReturn(Optional.of(order));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("spoofed-rider-token")))
                .thenReturn(Optional.of(session("attacker-id")));
        when(userRepository.findById("attacker-id")).thenReturn(Optional.of(
                UserEntity.builder().userId("attacker-id").email("shared@example.com").build()));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.getOrderTracking("ORD-LINKED-MISMATCH", "spoofed-rider-token"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
    }

    @Test
    void inactiveAssignedRiderCannotReadBuyerAddressOrLiveLocation() {
        DeliveryAgentEntity assigned = DeliveryAgentEntity.builder()
                .agentId("AGENT-INACTIVE").userId("rider-id").email("rider@example.com")
                .status("SUSPENDED").currentLatitude(new java.math.BigDecimal("30.0"))
                .currentLongitude(new java.math.BigDecimal("76.5")).build();
        OrderEntity order = OrderEntity.builder().orderId("ORD-INACTIVE-RIDER")
                .buyerEmail("buyer@example.com").deliveryAddress("Private buyer address")
                .deliveryAgent(assigned).status("PICKED_UP").build();
        when(orderRepository.findById("ORD-INACTIVE-RIDER")).thenReturn(Optional.of(order));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("inactive-rider-token")))
                .thenReturn(Optional.of(session("rider-id")));
        when(userRepository.findById("rider-id")).thenReturn(Optional.of(
                UserEntity.builder().userId("rider-id").email("rider@example.com").build()));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.getOrderTracking("ORD-INACTIVE-RIDER", "inactive-rider-token"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
    }

    @Test
    void linkedRiderCanUpdateLocationWithoutDependingOnMutableEmail() {
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("linked-token")))
                .thenReturn(Optional.of(session("rider-id")));
        DeliveryAgentEntity agent = DeliveryAgentEntity.builder()
                .agentId("AGENT-LINKED").userId("rider-id").email("old@example.com")
                .status("ACTIVE").build();
        when(deliveryAgentRepository.findById("AGENT-LINKED")).thenReturn(Optional.of(agent));
        when(orderRepository.findByDeliveryAgent_AgentId("AGENT-LINKED")).thenReturn(java.util.List.of(
                OrderEntity.builder().orderId("ORD-LINKED-UPDATE").status("PICKED_UP").build()));
        when(deliveryAgentRepository.save(any(DeliveryAgentEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = trackingService.updateLocation("AGENT-LINKED", 30.0, 76.5, "linked-token");

        assertEquals(Boolean.TRUE, result.get("stored"));
        verify(userRepository, never()).findById(anyString());
        verify(deliveryAgentRepository).save(agent);
    }

    @Test
    void nullExpirySessionIsRejectedWithoutProfileLookup() {
        UserSessionEntity malformed = session("rider-id");
        malformed.setExpiresAt(null);
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("malformed-token"))).thenReturn(Optional.of(malformed));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.updateLocation("AGENT-1", 30.0, 76.5, "malformed-token"));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verifyNoInteractions(deliveryAgentRepository);
    }


    @Test
    void buyerCanStillTrackOrderWhenAssignedRiderProfileIsInactive() {
        DeliveryAgentEntity inactiveRider = DeliveryAgentEntity.builder()
                .agentId("AGENT-INACTIVE").userId("rider-id").email("rider@example.com")
                .status("SUSPENDED").build();
        OrderEntity order = OrderEntity.builder().orderId("ORD-BUYER-TRACK")
                .buyerEmail("buyer@example.com").status("OUT_FOR_DELIVERY").deliveryOtp("7314")
                .deliveryAgent(inactiveRider).build();
        when(orderRepository.findById("ORD-BUYER-TRACK")).thenReturn(Optional.of(order));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("buyer-track-token")))
                .thenReturn(Optional.of(session("buyer-id")));
        when(userRepository.findById("buyer-id")).thenReturn(Optional.of(
                UserEntity.builder().userId("buyer-id").email("buyer@example.com").build()));

        var result = trackingService.getOrderTracking("ORD-BUYER-TRACK", "buyer-track-token");

        assertEquals("ORD-BUYER-TRACK", result.get("orderId"));
        assertEquals("7314", result.get("deliveryOtp"));
    }

    @Test
    void sessionWithoutUserIdIsRejectedBeforeProfileLookup() {
        UserSessionEntity malformed = session("rider-id");
        malformed.setUserId(" ");
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("missing-user-id-token"))).thenReturn(Optional.of(malformed));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.updateLocation("AGENT-1", 30.0, 76.5, "missing-user-id-token"));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verifyNoInteractions(deliveryAgentRepository);
    }


    @Test
    void assignedRiderCannotTrackOrderAfterDeliveryIsCompleted() {
        DeliveryAgentEntity assigned = DeliveryAgentEntity.builder()
                .agentId("AGENT-COMPLETE").userId("rider-id").email("rider@example.com")
                .status("ACTIVE").build();
        OrderEntity order = OrderEntity.builder().orderId("ORD-DELIVERED")
                .buyerEmail("buyer@example.com").deliveryAddress("Private buyer address")
                .status("DELIVERED").deliveryAgent(assigned).build();
        when(orderRepository.findById("ORD-DELIVERED")).thenReturn(Optional.of(order));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("completed-rider-token")))
                .thenReturn(Optional.of(session("rider-id")));
        when(userRepository.findById("rider-id")).thenReturn(Optional.of(
                UserEntity.builder().userId("rider-id").email("rider@example.com").build()));

        ApiException error = assertThrows(ApiException.class,
                () -> trackingService.getOrderTracking("ORD-DELIVERED", "completed-rider-token"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
    }

    @Test
    void buyerTrackingIncludesPersistedSellerCoordinatesWithoutAddressLookup() {
        SellerEntity seller = SellerEntity.builder().sellerId("SELLER-1").storeName("Local Store")
                .address("Main Road").locality("Kurali")
                .latitude(new java.math.BigDecimal("30.8321000"))
                .longitude(new java.math.BigDecimal("76.5791000")).locationVerified(true).build();
        OrderEntity order = OrderEntity.builder().orderId("ORD-MAP-COORDS")
                .buyerEmail("buyer@example.com").seller(seller).build();
        when(orderRepository.findById("ORD-MAP-COORDS")).thenReturn(Optional.of(order));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("buyer-map-token")))
                .thenReturn(Optional.of(session("buyer-id")));
        when(userRepository.findById("buyer-id")).thenReturn(Optional.of(
                UserEntity.builder().userId("buyer-id").email("buyer@example.com").build()));

        var result = trackingService.getOrderTracking("ORD-MAP-COORDS", "buyer-map-token");

        assertEquals(new java.math.BigDecimal("30.8321000"), result.get("sellerLatitude"));
        assertEquals(new java.math.BigDecimal("76.5791000"), result.get("sellerLongitude"));
    }


    @Test
    void buyerTrackingHidesRiderCoordinatesAfterDeliveryIsCompleted() {
        DeliveryAgentEntity assigned = DeliveryAgentEntity.builder()
                .agentId("AGENT-HISTORY").userId("rider-id").email("rider@example.com")
                .status("ACTIVE").fullName("Delivery Partner")
                .currentLatitude(new java.math.BigDecimal("30.0"))
                .currentLongitude(new java.math.BigDecimal("76.5"))
                .locationUpdatedAt(LocalDateTime.now()).build();
        OrderEntity order = OrderEntity.builder().orderId("ORD-HISTORY")
                .buyerEmail("buyer@example.com").status("DELIVERED").deliveryOtp("4821").deliveryAgent(assigned).build();
        when(orderRepository.findById("ORD-HISTORY")).thenReturn(Optional.of(order));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("buyer-history-token")))
                .thenReturn(Optional.of(session("buyer-id")));
        when(userRepository.findById("buyer-id")).thenReturn(Optional.of(
                UserEntity.builder().userId("buyer-id").email("buyer@example.com").build()));

        var result = trackingService.getOrderTracking("ORD-HISTORY", "buyer-history-token");

        assertEquals("Delivery Partner", result.get("agentName"));
        assertFalse(result.containsKey("deliveryOtp"));
        assertFalse(result.containsKey("agentLatitude"));
        assertFalse(result.containsKey("agentLongitude"));
        assertFalse(result.containsKey("agentLocationUpdatedAt"));
    }

    @Test
    void assignedRiderCanContinueLiveTrackingDuringOutForDeliveryStatus() {
        DeliveryAgentEntity assigned = DeliveryAgentEntity.builder()
                .agentId("AGENT-OUT").userId("rider-id").email("rider@example.com")
                .status("ACTIVE").currentLatitude(new java.math.BigDecimal("30.0"))
                .currentLongitude(new java.math.BigDecimal("76.5")).build();
        OrderEntity order = OrderEntity.builder().orderId("ORD-OUT")
                .buyerEmail("buyer@example.com").status("OUT_FOR_DELIVERY").deliveryAgent(assigned).build();
        when(orderRepository.findById("ORD-OUT")).thenReturn(Optional.of(order));
        when(sessionRepository.findBySessionToken(AuthService.hashSessionToken("rider-out-token")))
                .thenReturn(Optional.of(session("rider-id")));
        when(userRepository.findById("rider-id")).thenReturn(Optional.of(
                UserEntity.builder().userId("rider-id").email("rider@example.com").build()));

        var result = trackingService.getOrderTracking("ORD-OUT", "rider-out-token");

        assertEquals("AGENT-OUT", result.get("agentId"));
        assertEquals(new java.math.BigDecimal("30.0"), result.get("agentLatitude"));
        assertEquals(new java.math.BigDecimal("76.5"), result.get("agentLongitude"));
    }

    private UserSessionEntity session(String userId) {
        return UserSessionEntity.builder().sessionToken("token-" + userId).userId(userId)
                .activeRole(userId.startsWith("buyer") ? "BUYER" : "DELIVERY")
                .expiresAt(LocalDateTime.now().plusMinutes(30)).build();
    }
}
