package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.SearchTrendEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.SearchTrendRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SearchAnalyticsService {
    private final SearchTrendRepository searchTrendRepository;
    private final ApiRateLimitService rateLimit;

    public boolean recordSearch(String query, Authentication authentication, String remoteAddress) {
        if (query == null) return false;
        String normalized = query.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        if (normalized.isBlank() || normalized.length() > 255) return false;

        String displayQuery = query.trim().replaceAll("\\s+", " ");
        if (displayQuery.length() > 255) displayQuery = displayQuery.substring(0, 255);

        // Never trust client-supplied user IDs; only the authenticated session principal is authoritative.
        String authenticatedUserId = authentication != null
                && authentication.getPrincipal() instanceof UserEntity user ? user.getUserId() : null;
        String rateKey = authenticatedUserId != null ? "user:" + authenticatedUserId
                : "ip:" + (remoteAddress == null ? "unknown" : remoteAddress);
        rateLimit.requireAllowed("search-analytics", rateKey,
                authenticatedUserId == null ? 600 : 300, Duration.ofMinutes(1));

        searchTrendRepository.save(SearchTrendEntity.builder()
                .searchId(UUID.randomUUID().toString())
                .queryText(displayQuery)
                .normalizedQuery(normalized)
                .userId(authenticatedUserId)
                .createdAt(LocalDateTime.now())
                .build());
        return true;
    }
}
