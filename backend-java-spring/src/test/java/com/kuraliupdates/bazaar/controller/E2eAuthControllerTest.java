package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.dto.auth.UserResponse;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.E2eRunTagging;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class E2eAuthControllerTest {
    private static final String TOKEN = "0123456789abcdef0123456789abcdef";

    @Test
    void issuesSessionOnlyForStagingStrongTokenAndAllowlistedIdentity() {
        AuthService auth = mock(AuthService.class);
        E2eRunTagging tagging = mock(E2eRunTagging.class);
        var user = mock(UserResponse.class);
        when(tagging.optionalRunId("E2E-run_123", TOKEN)).thenReturn("E2E-run_123");
        when(auth.createStagingE2eSession("buyer@example.test", "BUYER", "E2E-run_123"))
                .thenReturn(new AuthService.AuthResult("issued-session", user, "session issued"));
        when(auth.registeredRoles("issued-session")).thenReturn(List.of("BUYER"));
        var controller = new E2eAuthController(auth, "staging", TOKEN, "buyer@example.test", tagging);

        var response = controller.issueToken(TOKEN, "E2E-run_123",
                Map.of("identifier", "buyer@example.test", "role", "BUYER"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("issued-session", response.getBody().get("token"));
        assertEquals(List.of("BUYER"), response.getBody().get("roles"));
        assertTrue(response.getHeaders().getCacheControl().contains("no-store"));
        verify(auth).createStagingE2eSession("buyer@example.test", "BUYER", "E2E-run_123");
    }

    @Test
    void failsClosedForProductionWeakOrIncorrectSecretAndNonAllowlistedIdentity() {
        AuthService auth = mock(AuthService.class);
        E2eRunTagging tagging = mock(E2eRunTagging.class);
        var production = new E2eAuthController(auth, "production", TOKEN, "buyer@example.test", tagging);
        var weak = new E2eAuthController(auth, "staging", "short", "buyer@example.test", tagging);
        var staging = new E2eAuthController(auth, "staging", TOKEN, "buyer@example.test", tagging);

        assertEquals(HttpStatus.NOT_FOUND, production.issueToken(TOKEN, null,
                Map.of("identifier", "buyer@example.test", "role", "BUYER")).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, weak.issueToken("short", null,
                Map.of("identifier", "buyer@example.test", "role", "BUYER")).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, staging.issueToken("wrong-secret", null,
                Map.of("identifier", "buyer@example.test", "role", "BUYER")).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, staging.issueToken(TOKEN, null,
                Map.of("identifier", "other@example.test", "role", "BUYER")).getStatusCode());

        verifyNoInteractions(auth, tagging);
    }

    @Test
    void rejectsMissingIdentityOrRoleBeforeCreatingAnySession() {
        AuthService auth = mock(AuthService.class);
        E2eRunTagging tagging = mock(E2eRunTagging.class);
        var controller = new E2eAuthController(auth, "staging", TOKEN, "buyer@example.test", tagging);

        assertEquals(HttpStatus.BAD_REQUEST, controller.issueToken(TOKEN, null, Map.of()).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, controller.issueToken(TOKEN, null,
                Map.of("identifier", "buyer@example.test", "role", " ")).getStatusCode());
        verifyNoInteractions(auth, tagging);
    }
}
