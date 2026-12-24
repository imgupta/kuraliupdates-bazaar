package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.E2eRunCleanupService;
import com.kuraliupdates.bazaar.service.E2eRunTagging;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class E2eRunCleanupControllerTest {
    @Test
    void cleanupRequiresAuthorizedRunAndDelegatesOnlyThatRunId() {
        E2eRunCleanupService cleanup = mock(E2eRunCleanupService.class);
        E2eRunTagging tagging = mock(E2eRunTagging.class);
        var result = mock(E2eRunCleanupService.CleanupResult.class);
        when(cleanup.cleanup("E2E-run_123")).thenReturn(result);
        var controller = new E2eRunCleanupController(cleanup, tagging);

        var response = controller.cleanup("E2E-run_123", "strong-staging-token");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertSame(result, response.getBody());
        assertTrue(response.getHeaders().getCacheControl().contains("no-store"));
        verify(tagging).requireAuthorized("E2E-run_123", "strong-staging-token");
        verify(cleanup).cleanup("E2E-run_123");
    }

    @Test
    void rejectedRunTokenPreventsAnyCleanupWrite() {
        E2eRunCleanupService cleanup = mock(E2eRunCleanupService.class);
        E2eRunTagging tagging = mock(E2eRunTagging.class);
        doThrow(new ApiException(HttpStatus.NOT_FOUND, "Not found"))
                .when(tagging).requireAuthorized("E2E-run_123", "wrong-token");
        var controller = new E2eRunCleanupController(cleanup, tagging);

        assertThrows(ApiException.class, () -> controller.cleanup("E2E-run_123", "wrong-token"));

        verifyNoInteractions(cleanup);
    }
}
