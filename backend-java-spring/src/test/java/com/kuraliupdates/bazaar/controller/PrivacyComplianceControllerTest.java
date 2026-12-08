package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.service.PrivacyComplianceService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PrivacyComplianceControllerTest {
    private final PrivacyComplianceService privacy = mock(PrivacyComplianceService.class);
    private final PrivacyComplianceController controller = new PrivacyComplianceController(privacy);

    private UsernamePasswordAuthenticationToken auth(String id, String role, Integer isAdmin) {
        UserEntity user = UserEntity.builder().userId(id).email(id + "@example.test").role(role).isAdmin(isAdmin).build();
        return new UsernamePasswordAuthenticationToken(user, "session", List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @Test
    void publicNoticeMetadataDoesNotRequireAnAccount() {
        Map<String,Object> expected = Map.of("version", "v1", "publicationStatus", "DRAFT");
        when(privacy.noticeMetadata()).thenReturn(expected);
        assertSame(expected, controller.noticeMetadata());
        verify(privacy).noticeMetadata();
    }

    @Test
    void acknowledgementAndPrivacyRequestsUseOnlyAuthenticatedUserIdentity() {
        var user = auth("buyer-1", "BUYER", 0);
        Map<String,String> acknowledgement = Map.of("version", "v1", "language", "pa");
        Map<String,String> request = Map.of("type", "ACCESS", "details", "Please provide my data");
        Map<String,Object> ackResult = Map.of("success", true);
        Map<String,Object> requestResult = Map.of("success", true, "requestId", "privacy-1");
        List<Map<String,Object>> ownRequests = List.of(Map.of("requestId", "privacy-1"));
        when(privacy.acknowledge("buyer-1", acknowledgement)).thenReturn(ackResult);
        when(privacy.createRequest("buyer-1", request)).thenReturn(requestResult);
        when(privacy.mine("buyer-1")).thenReturn(ownRequests);
        assertSame(ackResult, controller.acknowledge(acknowledgement, user));
        assertSame(requestResult, controller.createRequest(request, user));
        assertSame(ownRequests, controller.mine(user));
        verify(privacy).acknowledge("buyer-1", acknowledgement);
        verify(privacy).createRequest("buyer-1", request);
        verify(privacy).mine("buyer-1");
    }

    @Test
    void selfServiceRoutesRejectMissingOrMalformedPrincipalBeforeServiceAccess() {
        var malformed = new UsernamePasswordAuthenticationToken("buyer-1", "session");
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ResponseStatusException.class,
                () -> controller.acknowledge(Map.of(), null)).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ResponseStatusException.class,
                () -> controller.createRequest(Map.of(), malformed)).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ResponseStatusException.class,
                () -> controller.mine(null)).getStatusCode());
        verifyNoInteractions(privacy);
    }

    @Test
    void adminQueueUpdateAndComplianceConfigurationRequireAdminAndUseSessionActor() {
        var buyer = auth("buyer-1", "BUYER", 0);
        var admin = auth("admin-1", "ADMIN", 0);
        Map<String,String> update = Map.of("status", "IN_REVIEW", "resolutionNote", "Assigned for verification");
        Map<String,String> values = Map.of("MINIMUM_REGISTRATION_AGE", "18");
        List<Map<String,Object>> queue = List.of(Map.of("requestId", "privacy-1"));
        Map<String,Object> updated = Map.of("success", true, "status", "IN_REVIEW");
        Map<String,String> config = Map.of("MINIMUM_REGISTRATION_AGE", "18");
        Map<String,Object> configured = Map.of("success", true, "settings", config);
        when(privacy.queue("OPEN")).thenReturn(queue);
        when(privacy.update("privacy-1", update, "admin-1")).thenReturn(updated);
        when(privacy.config()).thenReturn(config);
        when(privacy.configure(values, "admin-1")).thenReturn(configured);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.queue("OPEN", buyer)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.update("privacy-1", update, buyer)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.config(buyer)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.configure(values, buyer)).getStatusCode());
        verifyNoInteractions(privacy);
        assertSame(queue, controller.queue("OPEN", admin));
        assertSame(updated, controller.update("privacy-1", update, admin));
        assertSame(config, controller.config(admin));
        assertSame(configured, controller.configure(values, admin));
        verify(privacy).queue("OPEN");
        verify(privacy).update("privacy-1", update, "admin-1");
        verify(privacy).config();
        verify(privacy).configure(values, "admin-1");
    }

    @Test
    void privacyMutationRoutesRejectNullOrEmptyBodiesWithBadRequest() {
        var user = auth("buyer-1", "BUYER", 0);
        var admin = auth("admin-1", "ADMIN", 0);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> controller.acknowledge(null, user)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> controller.createRequest(null, user)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> controller.update("privacy-1", null, admin)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> controller.configure(Map.of(), admin)).getStatusCode());
        verifyNoInteractions(privacy);
    }

    @Test
    void rootAdminFlagAlsoAllowsAdminComplianceOperations() {
        var root = auth("root-1", "BUYER", 1);
        when(privacy.config()).thenReturn(Map.of("PRIVACY_NOTICE_VERSION", "v1"));
        assertEquals("v1", controller.config(root).get("PRIVACY_NOTICE_VERSION"));
        verify(privacy).config();
    }
}
