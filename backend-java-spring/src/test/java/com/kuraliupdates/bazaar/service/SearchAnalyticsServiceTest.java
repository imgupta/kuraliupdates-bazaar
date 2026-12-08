package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.SearchTrendEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.SearchTrendRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchAnalyticsServiceTest {
    @Mock private SearchTrendRepository searchTrendRepository;
    @Mock private ApiRateLimitService rateLimit;
    @InjectMocks private SearchAnalyticsService service;

    @Test
    void anonymousSearchIsNormalizedAndRateLimitedByRemoteAddress() {
        assertTrue(service.recordSearch("  Fresh   Milk  ", null, "192.0.2.1"));

        verify(rateLimit).requireAllowed("search-analytics", "ip:192.0.2.1", 600,
                java.time.Duration.ofMinutes(1));
        ArgumentCaptor<SearchTrendEntity> captor = ArgumentCaptor.forClass(SearchTrendEntity.class);
        verify(searchTrendRepository).save(captor.capture());
        assertEquals("Fresh Milk", captor.getValue().getQueryText());
        assertEquals("fresh milk", captor.getValue().getNormalizedQuery());
        assertNull(captor.getValue().getUserId());
    }

    @Test
    void authenticatedSearchUsesVerifiedPrincipalAndAuthenticatedRateLimit() {
        UserEntity user = UserEntity.builder().userId("user-1").build();
        var authentication = new UsernamePasswordAuthenticationToken(user, null, List.of());

        assertTrue(service.recordSearch(" Bread ", authentication, "192.0.2.2"));

        verify(rateLimit).requireAllowed("search-analytics", "user:user-1", 300,
                java.time.Duration.ofMinutes(1));
        ArgumentCaptor<SearchTrendEntity> captor = ArgumentCaptor.forClass(SearchTrendEntity.class);
        verify(searchTrendRepository).save(captor.capture());
        assertEquals("user-1", captor.getValue().getUserId());
    }

    @Test
    void invalidSearchIsRejectedBeforeRateLimitOrPersistence() {
        assertFalse(service.recordSearch(null, null, "192.0.2.1"));
        assertFalse(service.recordSearch("   ", null, "192.0.2.1"));
        assertFalse(service.recordSearch("x".repeat(256), null, "192.0.2.1"));

        verifyNoInteractions(rateLimit, searchTrendRepository);
    }
}
