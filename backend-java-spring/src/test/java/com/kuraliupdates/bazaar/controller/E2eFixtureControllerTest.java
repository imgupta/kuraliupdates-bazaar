package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class E2eFixtureControllerTest {
    @Test
    void prepareRequiresRunAuthorizationAndReturnsNoStoreFixtureProjection() {
        E2eFixtureService fixtures = mock(E2eFixtureService.class);
        E2eRunTagging tagging = mock(E2eRunTagging.class);
        var request = new E2eFixtureService.PrepareRequest("seller-1", "agent-1", "professional-1", "buyer@example.test");
        var result = mock(E2eFixtureService.FixtureResult.class);
        when(fixtures.prepare("E2E-run_123", request)).thenReturn(result);
        var controller = new E2eFixtureController(fixtures, tagging, mock(ApiRateLimitService.class),
                mock(PortalHandoffService.class));

        var response = controller.prepare("E2E-run_123", "strong-staging-token", request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(result, response.getBody());
        assertTrue(response.getHeaders().getCacheControl().contains("no-store"));
        verify(tagging).requireAuthorized("E2E-run_123", "strong-staging-token");
        verify(fixtures).prepare("E2E-run_123", request);
    }

    @Test
    void fixturePreparationStopsBeforeServiceWhenRunTokenIsRejected() {
        E2eFixtureService fixtures = mock(E2eFixtureService.class);
        E2eRunTagging tagging = mock(E2eRunTagging.class);
        doThrow(new ApiException(HttpStatus.NOT_FOUND, "Not found"))
                .when(tagging).requireAuthorized("E2E-run_123", "bad-token");
        var controller = new E2eFixtureController(fixtures, tagging, mock(ApiRateLimitService.class),
                mock(PortalHandoffService.class));

        assertThrows(ApiException.class, () -> controller.prepare("E2E-run_123", "bad-token",
                new E2eFixtureService.PrepareRequest("seller-1", "agent-1", "professional-1", "buyer@example.test")));
        verifyNoInteractions(fixtures);
    }

    @Test
    void portalExpiryCleanupUsesAuthorizedRunAndReturnsDeletedRowCount() {
        PortalHandoffService handoffs = mock(PortalHandoffService.class);
        E2eRunTagging tagging = mock(E2eRunTagging.class);
        when(handoffs.cleanupExpired()).thenReturn(4);
        var controller = new E2eFixtureController(mock(E2eFixtureService.class), tagging,
                mock(ApiRateLimitService.class), handoffs);

        var response = controller.cleanupExpiredPortalHandoffs("E2E-run_123", "strong-staging-token");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(4, response.getBody().get("deletedRows"));
        verify(tagging).requireAuthorized("E2E-run_123", "strong-staging-token");
        verify(handoffs).cleanupExpired();
    }

    @Test
    void rateLimitProbeVerifiesSecondRequestIsRejectedAndAlwaysClearsProbeBucket() {
        ApiRateLimitService rateLimit = mock(ApiRateLimitService.class);
        E2eRunTagging tagging = mock(E2eRunTagging.class);
        doNothing().doThrow(new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Rate limited"))
                .when(rateLimit).requireAllowed(eq("e2e-rate-limit-probe"), anyString(), eq(1), eq(Duration.ofMinutes(1)));
        var controller = new E2eFixtureController(mock(E2eFixtureService.class), tagging,
                rateLimit, mock(PortalHandoffService.class));

        var response = controller.verifyRateLimit("E2E-run_123", "strong-staging-token");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(true, response.getBody().get("rateLimitVerified"));
        verify(rateLimit, times(2)).requireAllowed(eq("e2e-rate-limit-probe"), anyString(), eq(1), eq(Duration.ofMinutes(1)));
        verify(rateLimit).clearBucket(eq("e2e-rate-limit-probe"), anyString());
    }
}
