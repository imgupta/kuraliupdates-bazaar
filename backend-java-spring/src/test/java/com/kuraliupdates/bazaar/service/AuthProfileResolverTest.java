package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.DailyHelpProfessionalEntity;
import com.kuraliupdates.bazaar.entity.DeliveryAgentEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.DailyHelpProfessionalRepository;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthProfileResolverTest {
    @Mock private SellerRepository sellerRepository;
    @Mock private DailyHelpProfessionalRepository dailyHelpProfessionalRepository;
    @Mock private DeliveryAgentRepository deliveryAgentRepository;

    @Test
    void linkedSellerProfileTakesPrecedenceOverLegacyContactMatches() {
        UserEntity user = UserEntity.builder()
                .userId("user-1")
                .email("buyer@example.com")
                .phone("9876543210")
                .build();
        SellerEntity linked = SellerEntity.builder().sellerId("seller-linked").build();
        when(sellerRepository.findByUserId("user-1")).thenReturn(Optional.of(linked));

        assertSame(linked, AuthProfileResolver.findSellerProfile(user, sellerRepository).orElseThrow());
        verify(sellerRepository, never()).findByEmailIgnoreCase(anyString());
        verify(sellerRepository, never()).findByPhone(anyString());
    }

    @Test
    void deliveryEmailFallbackIsOnlyAllowedForLegacyUnlinkedProfiles() {
        UserEntity user = UserEntity.builder()
                .userId("user-1")
                .email("rider@example.com")
                .build();
        DeliveryAgentEntity legacy = DeliveryAgentEntity.builder()
                .agentId("agent-legacy")
                .email("rider@example.com")
                .userId(null)
                .build();
        when(deliveryAgentRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        when(deliveryAgentRepository.findByEmailIgnoreCase("rider@example.com")).thenReturn(Optional.of(legacy));

        assertSame(legacy, AuthProfileResolver.findDeliveryProfile(user, deliveryAgentRepository).orElseThrow());
    }

    @Test
    void deliveryProfileDoesNotUseEmailFallbackWhenAccountHasNoStableUserId() {
        UserEntity user = UserEntity.builder().email("rider@example.com").build();

        assertTrue(AuthProfileResolver.findDeliveryProfile(user, deliveryAgentRepository).isEmpty());
        verifyNoInteractions(deliveryAgentRepository);
    }

    @Test
    void sellerContactFallbackCannotResolveAProfileLinkedToAnotherAccount() {
        UserEntity user = UserEntity.builder().userId("user-1")
                .email("same@example.com").phone("9876543210").build();
        SellerEntity linkedToOtherAccount = SellerEntity.builder().sellerId("seller-other")
                .userId("user-2").email("same@example.com").phone("9876543210").build();
        when(sellerRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        when(sellerRepository.findByEmailIgnoreCase("same@example.com"))
                .thenReturn(Optional.of(linkedToOtherAccount));
        when(sellerRepository.findByPhone("9876543210")).thenReturn(Optional.of(linkedToOtherAccount));

        assertTrue(AuthProfileResolver.findSellerProfile(user, sellerRepository).isEmpty());
    }

    @Test
    void sellerContactFallbackStillResolvesAnUnlinkedLegacyProfile() {
        UserEntity user = UserEntity.builder().userId("user-1")
                .email("legacy@example.com").phone("9876543210").build();
        SellerEntity legacy = SellerEntity.builder().sellerId("seller-legacy")
                .userId(null).email("legacy@example.com").build();
        when(sellerRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        when(sellerRepository.findByEmailIgnoreCase("legacy@example.com")).thenReturn(Optional.of(legacy));

        assertSame(legacy, AuthProfileResolver.findSellerProfile(user, sellerRepository).orElseThrow());
        verify(sellerRepository, never()).findByPhone(anyString());
    }

    @Test
    void sellerProfileLookupRequiresAStableAuthenticatedUserId() {
        UserEntity user = UserEntity.builder().email("legacy@example.com").phone("9876543210").build();

        assertTrue(AuthProfileResolver.findSellerProfile(user, sellerRepository).isEmpty());
        verifyNoInteractions(sellerRepository);
    }

    @Test
    void dailyHelpPhoneFallbackAcceptsOnlyUnlinkedLegacyProfiles() {
        UserEntity user = UserEntity.builder().userId("user-1").phone("9876543210").build();
        DailyHelpProfessionalEntity legacy = DailyHelpProfessionalEntity.builder()
                .professionalId("professional-legacy").userId(null).phone("9876543210").build();
        when(dailyHelpProfessionalRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        when(dailyHelpProfessionalRepository.findByPhone("9876543210")).thenReturn(Optional.of(legacy));

        assertSame(legacy, AuthProfileResolver.findProfessionalProfile(user, dailyHelpProfessionalRepository).orElseThrow());
    }

    @Test
    void dailyHelpPhoneFallbackCannotResolveAProfileLinkedToAnotherAccount() {
        UserEntity user = UserEntity.builder().userId("user-1").phone("9876543210").build();
        DailyHelpProfessionalEntity linkedToOtherAccount = DailyHelpProfessionalEntity.builder()
                .professionalId("professional-other").userId("user-2").phone("9876543210").build();
        when(dailyHelpProfessionalRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        when(dailyHelpProfessionalRepository.findByPhone("9876543210"))
                .thenReturn(Optional.of(linkedToOtherAccount));

        assertTrue(AuthProfileResolver.findProfessionalProfile(user, dailyHelpProfessionalRepository).isEmpty());
    }

    @Test
    void dailyHelpProfileLookupRequiresAStableAuthenticatedUserId() {
        UserEntity user = UserEntity.builder().phone("9876543210").build();

        assertTrue(AuthProfileResolver.findProfessionalProfile(user, dailyHelpProfessionalRepository).isEmpty());
        verifyNoInteractions(dailyHelpProfessionalRepository);
    }

    @Test
    void sellerPhoneFallbackStillResolvesAnUnlinkedLegacyProfile() {
        UserEntity user = UserEntity.builder().userId("user-1").phone("9876543210").build();
        SellerEntity legacy = SellerEntity.builder().sellerId("seller-phone-legacy")
                .userId(null).phone("9876543210").build();
        when(sellerRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        when(sellerRepository.findByPhone("9876543210")).thenReturn(Optional.of(legacy));

        assertSame(legacy, AuthProfileResolver.findSellerProfile(user, sellerRepository).orElseThrow());
    }

    @Test
    void linkedDailyHelpProfileTakesPrecedenceOverPhoneFallback() {
        UserEntity user = UserEntity.builder().userId("user-1").phone("9876543210").build();
        DailyHelpProfessionalEntity linked = DailyHelpProfessionalEntity.builder()
                .professionalId("professional-linked").userId("user-1").phone("old-phone").build();
        when(dailyHelpProfessionalRepository.findByUserId("user-1")).thenReturn(Optional.of(linked));

        assertSame(linked, AuthProfileResolver.findProfessionalProfile(user, dailyHelpProfessionalRepository).orElseThrow());
        verify(dailyHelpProfessionalRepository, never()).findByPhone(anyString());
    }

}
