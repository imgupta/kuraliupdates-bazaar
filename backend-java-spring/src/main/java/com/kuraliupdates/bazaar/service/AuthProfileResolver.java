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
 * USER_ID is authoritative. Contact fallbacks are accepted only for legacy
 * profiles that have not yet been linked to any account.
 */
public final class AuthProfileResolver {

    private AuthProfileResolver() {}

    private static boolean isLegacyUnlinked(String profileUserId) {
        return profileUserId == null || profileUserId.isBlank();
    }

    private static boolean hasStableUserId(UserEntity user) {
        return user.getUserId() != null && !user.getUserId().isBlank();
    }

    public static Optional<SellerEntity> findSellerProfile(UserEntity user, SellerRepository sellerRepository) {
        if (!hasStableUserId(user)) return Optional.empty();

        Optional<SellerEntity> linked = sellerRepository.findByUserId(user.getUserId());
        if (linked.isPresent()) return linked;

        if (user.getEmail() != null) {
            Optional<SellerEntity> byEmail = sellerRepository.findByEmailIgnoreCase(user.getEmail())
                    .filter(profile -> isLegacyUnlinked(profile.getUserId()));
            if (byEmail.isPresent()) return byEmail;
        }
        return user.getPhone() == null ? Optional.empty()
                : sellerRepository.findByPhone(user.getPhone())
                        .filter(profile -> isLegacyUnlinked(profile.getUserId()));
    }

    public static boolean sellerProfileExists(UserEntity user, SellerRepository sellerRepository) {
        return findSellerProfile(user, sellerRepository).isPresent();
    }

    public static Optional<DeliveryAgentEntity> findDeliveryProfile(UserEntity user, DeliveryAgentRepository deliveryAgentRepository) {
        if (!hasStableUserId(user)) return Optional.empty();
        Optional<DeliveryAgentEntity> linked = deliveryAgentRepository.findByUserId(user.getUserId());
        if (linked.isPresent()) return linked;

        // Email-only fallback is permitted solely for legacy profiles without a
        // USER_ID link. A profile linked to another account never falls back.
        if (user.getEmail() == null) return Optional.empty();
        return deliveryAgentRepository.findByEmailIgnoreCase(user.getEmail())
                .filter(profile -> isLegacyUnlinked(profile.getUserId()));
    }

    public static boolean deliveryProfileExists(UserEntity user, DeliveryAgentRepository deliveryAgentRepository) {
        return findDeliveryProfile(user, deliveryAgentRepository).isPresent();
    }

    public static Optional<DailyHelpProfessionalEntity> findProfessionalProfile(UserEntity user, DailyHelpProfessionalRepository dailyHelpProfessionalRepository) {
        if (!hasStableUserId(user)) return Optional.empty();
        Optional<DailyHelpProfessionalEntity> linked =
                dailyHelpProfessionalRepository.findByUserId(user.getUserId());
        if (linked.isPresent()) return linked;

        return user.getPhone() == null ? Optional.empty()
                : dailyHelpProfessionalRepository.findByPhone(user.getPhone())
                        .filter(profile -> isLegacyUnlinked(profile.getUserId()));
    }

    public static boolean professionalProfileExists(UserEntity user, DailyHelpProfessionalRepository dailyHelpProfessionalRepository) {
        return findProfessionalProfile(user, dailyHelpProfessionalRepository).isPresent();
    }
}
