package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.DailyHelpProfessionalEntity;
import com.kuraliupdates.bazaar.entity.DeliveryAgentEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.DailyHelpProfessionalRepository;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;

import java.util.Optional;

/**
 * Resolves the role-specific profile attached to an authenticated account.
 * USER_ID is authoritative; mutable contacts never grant profile ownership.
 */
public final class AuthProfileResolver {

    private AuthProfileResolver() {}


    private static boolean hasStableUserId(UserEntity user) {
        return user != null && user.getUserId() != null && !user.getUserId().isBlank();
    }

    public static Optional<SellerEntity> findSellerProfile(UserEntity user, SellerRepository sellerRepository) {
        if (!hasStableUserId(user)) return Optional.empty();

        return sellerRepository.findByUserId(user.getUserId());
    }

    public static boolean sellerProfileExists(UserEntity user, SellerRepository sellerRepository) {
        return findSellerProfile(user, sellerRepository).isPresent();
    }

    public static Optional<DeliveryAgentEntity> findDeliveryProfile(UserEntity user, DeliveryAgentRepository deliveryAgentRepository) {
        if (!hasStableUserId(user)) return Optional.empty();
        return deliveryAgentRepository.findByUserId(user.getUserId());
    }

    public static boolean deliveryProfileExists(UserEntity user, DeliveryAgentRepository deliveryAgentRepository) {
        return findDeliveryProfile(user, deliveryAgentRepository).isPresent();
    }

    public static Optional<DailyHelpProfessionalEntity> findProfessionalProfile(UserEntity user, DailyHelpProfessionalRepository dailyHelpProfessionalRepository) {
        if (!hasStableUserId(user)) return Optional.empty();
        return dailyHelpProfessionalRepository.findByUserId(user.getUserId());
    }

    public static boolean professionalProfileExists(UserEntity user, DailyHelpProfessionalRepository dailyHelpProfessionalRepository) {
        return findProfessionalProfile(user, dailyHelpProfessionalRepository).isPresent();
    }
}
