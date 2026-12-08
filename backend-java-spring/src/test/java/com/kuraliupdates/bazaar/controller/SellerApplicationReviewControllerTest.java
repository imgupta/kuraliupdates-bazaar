package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerApplicationReviewService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SellerApplicationReviewControllerTest {
    private final SellerApplicationReviewService service = mock(SellerApplicationReviewService.class);
    private final SellerApplicationReviewController controller = new SellerApplicationReviewController(service);

    private UsernamePasswordAuthenticationToken admin() {
        UserEntity user = UserEntity.builder().userId("admin-1").email("admin@example.test")
                .name("Admin").role("ADMIN").build();
        return new UsernamePasswordAuthenticationToken(user, "session",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void auditReadDelegatesApplicationIdToReviewService() {
        List<Map<String,Object>> expected = List.of(Map.of("action", "DOCUMENT_VERIFIED"));
        when(service.audit("APP-1")).thenReturn(expected);

        assertSame(expected, controller.audit("APP-1"));
        verify(service).audit("APP-1");
    }

    @Test
    void assignmentUsesStableAuthenticatedAdminUserIdNotAuthenticationName() {
        Map<String,String> body = Map.of("assignedTo", "reviewer-1");
        Map<String,Object> expected = Map.of("applicationId", "APP-1", "assignedTo", "reviewer-1");
        when(service.assign("APP-1", "reviewer-1", "admin-1")).thenReturn(expected);

        assertSame(expected, controller.assign("APP-1", body, admin()));

        verify(service).assign("APP-1", "reviewer-1", "admin-1");
    }

    @Test
    void documentReviewUsesStableAuthenticatedAdminUserIdAndRequestDecision() {
        Map<String,String> body = Map.of("decision", "REJECTED", "reason", "Upload a clearer certificate");
        Map<String,Object> expected = Map.of("documentId", "DOC-1", "verificationStatus", "REJECTED");
        when(service.reviewDocument("APP-1", "DOC-1", "REJECTED",
                "Upload a clearer certificate", "admin-1")).thenReturn(expected);

        assertSame(expected, controller.reviewDocument("APP-1", "DOC-1", body, admin()));

        verify(service).reviewDocument("APP-1", "DOC-1", "REJECTED",
                "Upload a clearer certificate", "admin-1");
    }

    @Test
    void documentDownloadIsAttachmentNoStoreAndNosniff() {
        byte[] bytes = "%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        when(service.download("APP-1", "DOC-1")).thenReturn(Map.of(
                "name", "front photo.pdf", "type", "application/pdf", "data", bytes));

        var response = controller.download("APP-1", "DOC-1");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertArrayEquals(bytes, response.getBody());
        assertEquals("application/pdf", response.getHeaders().getContentType().toString());
        assertTrue(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION).contains("attachment"));
        assertEquals("nosniff", response.getHeaders().getFirst("X-Content-Type-Options"));
        assertTrue(response.getHeaders().getCacheControl().contains("no-store"));
        verify(service).download("APP-1", "DOC-1");
    }

    @Test
    void assignmentAndReviewRejectMalformedPrincipalBeforeCallingService() {
        var malformed = new UsernamePasswordAuthenticationToken("admin-1", "session");
        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ApiException.class, () -> controller.assign("APP-1", Map.of(), malformed)).getStatus());
        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ApiException.class, () -> controller.reviewDocument("APP-1", "DOC-1", Map.of(), null)).getStatus());
        verifyNoInteractions(service);
    }
}
