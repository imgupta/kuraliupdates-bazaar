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
    void deliveryEmailCannotGrantUnlinkedProfileOwnership() {
        UserEntity user = UserEntity.builder().userId("user-1").email("rider@example.com").build();
        when(deliveryAgentRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        assertTrue(AuthProfileResolver.findDeliveryProfile(user, deliveryAgentRepository).isEmpty());
        verifyNoMoreInteractions(deliveryAgentRepository);
    }

    @Test
    void deliveryProfileDoesNotUseEmailFallbackWhenAccountHasNoStableUserId() {
        UserEntity user = UserEntity.builder().email("rider@example.com").build();

        assertTrue(AuthProfileResolver.findDeliveryProfile(user, deliveryAgentRepository).isEmpty());
        verifyNoInteractions(deliveryAgentRepository);
    }

    @Test
    void sellerContactCannotResolveAnotherAccount() {
        UserEntity user = UserEntity.builder().userId("user-1").email("same@example.com").phone("9876543210").build();
        when(sellerRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        assertTrue(AuthProfileResolver.findSellerProfile(user, sellerRepository).isEmpty());
        verifyNoMoreInteractions(sellerRepository);
    }

    @Test
    void sellerEmailCannotGrantUnlinkedProfileOwnership() {
        UserEntity user = UserEntity.builder().userId("user-1").email("same@example.com").phone("9876543210").build();
        when(sellerRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        assertTrue(AuthProfileResolver.findSellerProfile(user, sellerRepository).isEmpty());
        verifyNoMoreInteractions(sellerRepository);
    }

    @Test
    void sellerProfileLookupRequiresAStableAuthenticatedUserId() {
        UserEntity user = UserEntity.builder().email("legacy@example.com").phone("9876543210").build();

        assertTrue(AuthProfileResolver.findSellerProfile(user, sellerRepository).isEmpty());
        verifyNoInteractions(sellerRepository);
    }

    @Test
    void dailyHelpPhoneCannotGrantUnlinkedProfileOwnership() {
        UserEntity user = UserEntity.builder().userId("user-1").phone("9876543210").build();
        when(dailyHelpProfessionalRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        assertTrue(AuthProfileResolver.findProfessionalProfile(user, dailyHelpProfessionalRepository).isEmpty());
        verifyNoMoreInteractions(dailyHelpProfessionalRepository);
    }

    @Test
    void dailyHelpPhoneCannotResolveAnotherAccount() {
        UserEntity user = UserEntity.builder().userId("user-1").phone("9876543210").build();
        when(dailyHelpProfessionalRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        assertTrue(AuthProfileResolver.findProfessionalProfile(user, dailyHelpProfessionalRepository).isEmpty());
        verifyNoMoreInteractions(dailyHelpProfessionalRepository);
    }

    @Test
    void dailyHelpProfileLookupRequiresAStableAuthenticatedUserId() {
        UserEntity user = UserEntity.builder().phone("9876543210").build();

        assertTrue(AuthProfileResolver.findProfessionalProfile(user, dailyHelpProfessionalRepository).isEmpty());
        verifyNoInteractions(dailyHelpProfessionalRepository);
    }

    @Test
    void sellerPhoneCannotGrantUnlinkedProfileOwnership() {
        UserEntity user = UserEntity.builder().userId("user-1").email("same@example.com").phone("9876543210").build();
        when(sellerRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        assertTrue(AuthProfileResolver.findSellerProfile(user, sellerRepository).isEmpty());
        verifyNoMoreInteractions(sellerRepository);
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
