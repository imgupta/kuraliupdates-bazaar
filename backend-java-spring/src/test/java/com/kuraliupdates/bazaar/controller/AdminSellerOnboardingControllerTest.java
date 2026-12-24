package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerOnboardingLeadService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

class AdminSellerOnboardingControllerTest {
    private final SellerOnboardingLeadService leads = mock(SellerOnboardingLeadService.class);
    private final AdminSellerOnboardingController controller = new AdminSellerOnboardingController(leads);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void leadListAssigneesSummaryActivityAndNotesReadsDelegateToService() {
        List<Map<String,Object>> leadsResult = List.of(Map.of("leadId", "lead-1"));
        List<Map<String,Object>> assignees = List.of(Map.of("userId", "admin-1"));
        List<Map<String,Object>> activity = List.of(Map.of("action", "CREATED"));
        List<Map<String,Object>> notes = List.of(Map.of("note", "Call back"));
        Map<String,Object> summary = Map.of("open", 2);
        when(leads.list("CONTACT_VERIFIED", "Kurali", 1, 25, true)).thenReturn(leadsResult);
        when(leads.assignees()).thenReturn(assignees);
        when(leads.summary()).thenReturn(summary);
        when(leads.activity("lead-1")).thenReturn(activity);
        when(leads.notes("lead-1")).thenReturn(notes);

        assertSame(leadsResult, controller.list("CONTACT_VERIFIED", "Kurali", 1, 25, true));
        assertSame(assignees, controller.assignees());
        assertSame(summary, controller.summary());
        assertSame(activity, controller.activity("lead-1"));
        assertSame(notes, controller.notes("lead-1"));
    }

    @Test
    void resendContactOtpsUsesAuthenticatedAdminActor() {
        authenticateAdmin("admin-user-4");
        Map<String,Object> expected = Map.of("leadId", "lead-1", "status", "OTP_SENT");
        when(leads.resendContactOtpsByAdmin("lead-1", "admin-user-4")).thenReturn(expected);

        assertSame(expected, controller.resendContactOtps("lead-1"));
        verify(leads).resendContactOtpsByAdmin("lead-1", "admin-user-4");
    }

    @Test
    void leadUpdateUsesAuthenticatedAdminUserIdInsteadOfRequestSuppliedActor() {
        authenticateAdmin("admin-user-1");
        when(leads.update(eq("lead-1"), eq("admin-user-1"), eq("Case Manager"),
                eq("IN_PROGRESS"), eq("2026-11-07T10:00:00"), eq("Called buyer")))
                .thenReturn(Map.of("success", true));

        var result = controller.update("lead-1", Map.of(
                "assignedTo", "Case Manager",
                "status", "IN_PROGRESS",
                "followUpAt", "2026-11-07T10:00:00",
                "outcome", "Called buyer",
                "actor", "spoofed-admin"));

        assertEquals(Boolean.TRUE, result.get("success"));
        verify(leads).update("lead-1", "admin-user-1", "Case Manager",
                "IN_PROGRESS", "2026-11-07T10:00:00", "Called buyer");
    }

    @Test
    void leadNoteUsesAuthenticatedAdminUserIdAsAuditAuthor() {
        authenticateAdmin("admin-user-2");
        when(leads.addNote("lead-2", "admin-user-2", "Called applicant", "CONTACTED", null))
                .thenReturn(Map.of("success", true));

        var result = controller.addNote("lead-2", Map.of(
                "note", "Called applicant", "outcome", "CONTACTED", "actor", "spoofed-admin"));

        assertEquals(Boolean.TRUE, result.get("success"));
        verify(leads).addNote("lead-2", "admin-user-2", "Called applicant", "CONTACTED", null);
    }

    @Test
    void leadMutationRejectsMissingAuthenticatedUserPrincipal() {
        SecurityContextHolder.clearContext();

        ApiException error = assertThrows(ApiException.class,
                () -> controller.update("lead-3", Map.of("status", "IN_PROGRESS")));

        assertEquals(org.springframework.http.HttpStatus.FORBIDDEN, error.getStatus());
        verifyNoInteractions(leads);
    }

    @Test
    void nullLeadMutationBodiesReturnBadRequestBeforeServiceAccess() {
        authenticateAdmin("admin-user-3");

        ApiException updateError = assertThrows(ApiException.class,
                () -> controller.update("lead-3", null));
        ApiException noteError = assertThrows(ApiException.class,
                () -> controller.addNote("lead-3", null));

        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, updateError.getStatus());
        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, noteError.getStatus());
        verifyNoInteractions(leads);
    }

    private void authenticateAdmin(String userId) {
        UserEntity admin = UserEntity.builder().userId(userId).email(userId + "@kuraliupdates.test")
                .role("ADMIN").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, "n/a",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }
}
