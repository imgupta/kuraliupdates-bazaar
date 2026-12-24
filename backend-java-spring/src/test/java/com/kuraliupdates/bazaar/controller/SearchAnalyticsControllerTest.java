package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.service.SearchAnalyticsService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SearchAnalyticsControllerTest {
    @Test
    void returnsBadRequestWhenServiceRejectsInvalidQueries() {
        SearchAnalyticsService service = mock(SearchAnalyticsService.class);
        SearchAnalyticsController controller = new SearchAnalyticsController(service);
        when(service.recordSearch(any(), any(), any())).thenReturn(false);

        assertEquals(HttpStatus.BAD_REQUEST, controller.recordSearch(null, null, null).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, controller.recordSearch(
                new SearchAnalyticsController.SearchEventRequest(" ", null), null, null).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, controller.recordSearch(
                new SearchAnalyticsController.SearchEventRequest("x".repeat(256), null), null, null).getStatusCode());
    }

    @Test
    void delegatesSearchAndRemoteAddressToServiceAndReturnsAccepted() {
        SearchAnalyticsService service = mock(SearchAnalyticsService.class);
        SearchAnalyticsController controller = new SearchAnalyticsController(service);
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("203.0.113.10");
        when(service.recordSearch("milk", null, "203.0.113.10")).thenReturn(true);

        var response = controller.recordSearch(
                new SearchAnalyticsController.SearchEventRequest("milk", "untrusted-user"), null, request);

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        verify(service).recordSearch("milk", null, "203.0.113.10");
    }

    @Test
    void delegatesAuthenticatedPrincipalWithoutReadingClientUserId() {
        SearchAnalyticsService service = mock(SearchAnalyticsService.class);
        SearchAnalyticsController controller = new SearchAnalyticsController(service);
        var authentication = new UsernamePasswordAuthenticationToken("verified-principal", null, List.of());
        when(service.recordSearch("milk", authentication, null)).thenReturn(true);

        var response = controller.recordSearch(
                new SearchAnalyticsController.SearchEventRequest("milk", "attacker-controlled-user"),
                authentication, null);

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        verify(service).recordSearch("milk", authentication, null);
    }
}
