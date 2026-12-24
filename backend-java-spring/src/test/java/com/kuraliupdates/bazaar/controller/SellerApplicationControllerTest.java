package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SellerApplicationControllerTest {
    private final AuthService auth = mock(AuthService.class);
    private final SellerApplicationDirectoryService directory = mock(SellerApplicationDirectoryService.class);
    private final SellerApplicationReadService reads = mock(SellerApplicationReadService.class);
    private final SellerApplicationSubmissionService submissions = mock(SellerApplicationSubmissionService.class);
    private final SellerApplicationStatusService statuses = mock(SellerApplicationStatusService.class);
    private final SellerApplicationCommandService commands = mock(SellerApplicationCommandService.class);
    private final SellerApplicationReviewService reviews = mock(SellerApplicationReviewService.class);
    private final SellerApplicationController controller = new SellerApplicationController(
            auth, directory, reads, submissions, statuses, commands, reviews);

    private UsernamePasswordAuthenticationToken admin() {
        UserEntity user = UserEntity.builder().userId("admin-42").email("admin@example.test").role("ADMIN").build();
        return new UsernamePasswordAuthenticationToken(user, "session",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void selfServiceRequiresActiveSellerRoleAndUsesAuthenticatedUser() {
        UserEntity seller = UserEntity.builder().userId("seller-user-1").role("SELLER").build();
        Map<String,Object> body = Map.of("businessName", "Kurali Store");
        Map<String,Object> expected = Map.of("applicationId", "app-1");
        when(auth.requireUser("seller-session")).thenReturn(seller);
        when(auth.requireSessionRole("seller-session")).thenReturn("SELLER");
        when(commands.createOrResumeSelf(seller, body)).thenReturn(expected);

        assertSame(expected, controller.createOrResumeSelf("Bearer seller-session", body));
        verify(commands).createOrResumeSelf(seller, body);

        when(auth.requireSessionRole("seller-session")).thenReturn("BUYER");
        ApiException denied = assertThrows(ApiException.class,
                () -> controller.createOrResumeSelf("Bearer seller-session", body));
        assertEquals(HttpStatus.FORBIDDEN, denied.getStatus());
        verifyNoMoreInteractions(commands);
    }

    @Test
    void adminCreateUpdateSubmitAndStatusUseStableAuthenticatedUserId() {
        var actor = admin();
        Map<String,Object> body = Map.of("businessName", "Kurali Store");
        Map<String,Object> expected = Map.of("applicationId", "app-1", "success", true);
        when(commands.createAdmin(body, "admin-42")).thenReturn(expected);
        when(commands.updateAdmin("app-1", body, "admin-42")).thenReturn(expected);
        when(submissions.submit("app-1", "admin-42", false, null)).thenReturn(expected);
        when(statuses.changeStatus("app-1", "APPROVED", "Verified", "admin-42")).thenReturn(expected);

        assertSame(expected, controller.create(body, actor));
        assertSame(expected, controller.update("app-1", body, actor));
        assertSame(expected, controller.submit("app-1", actor));
        assertSame(expected, controller.status("app-1", Map.of("status", "APPROVED", "reason", "Verified"), actor));

        verify(commands).createAdmin(body, "admin-42");
        verify(commands).updateAdmin("app-1", body, "admin-42");
        verify(submissions).submit("app-1", "admin-42", false, null);
        verify(statuses).changeStatus("app-1", "APPROVED", "Verified", "admin-42");
    }

    @Test
    void nonAdministratorCannotUseAdminApplicationCommands() {
        var seller = new UsernamePasswordAuthenticationToken(
                UserEntity.builder().userId("seller-user-1").role("SELLER").build(), "session",
                List.of(new SimpleGrantedAuthority("ROLE_SELLER")));

        ApiException denied = assertThrows(ApiException.class,
                () -> controller.create(Map.of("businessName", "Kurali Store"), seller));

        assertEquals(HttpStatus.FORBIDDEN, denied.getStatus());
        verifyNoInteractions(commands, submissions, statuses, reviews);
    }

    @Test
    void adminDocumentUploadUsesAuthenticatedActorAndRejectsMalformedPrincipal() throws Exception {
        var file = new MockMultipartFile("file", "registration.pdf", "application/pdf",
                new byte[]{'%', 'P', 'D', 'F'});
        Map<String,Object> expected = Map.of("documentId", "doc-1");
        when(reviews.upload(eq("app-1"), eq("BUSINESS_LICENSE"), eq("registration.pdf"),
                eq("application/pdf"), eq(4L), any(byte[].class), eq("admin-42"))).thenReturn(expected);

        assertSame(expected, controller.adminUpload("app-1", "BUSINESS_LICENSE", file, admin()));
        verify(reviews).upload(eq("app-1"), eq("BUSINESS_LICENSE"), eq("registration.pdf"),
                eq("application/pdf"), eq(4L), any(byte[].class), eq("admin-42"));

        var malformed = new UsernamePasswordAuthenticationToken("admin@example.test", "session",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        ApiException error = assertThrows(ApiException.class,
                () -> controller.adminUpload("app-1", "BUSINESS_LICENSE", file, malformed));
        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
    }

    @Test
    void sellerTokenControlsReadUpdateDocumentsUploadAndAgreementSubmission() throws Exception {
        Map<String,Object> draft = Map.of("applicationId", "app-1", "status", "DRAFT");
        Map<String,Object> updated = Map.of("applicationId", "app-1", "success", true);
        List<Map<String,Object>> documents = List.of(Map.of("documentId", "doc-1"));
        when(reads.read("app-1", true, "application-token")).thenReturn(draft);
        when(commands.updateApplicant("app-1", "application-token", Map.of("ownerName", "Owner")))
                .thenReturn(updated);
        when(reviews.documents("app-1")).thenReturn(documents);
        when(reviews.upload(eq("app-1"), eq("BUSINESS_LICENSE"), eq("license.pdf"), eq("application/pdf"),
                eq(4L), any(byte[].class), eq("SELLER"))).thenReturn(updated);
        when(submissions.submit("app-1", "SELLER", true, "application-token")).thenReturn(updated);
        var file = new MockMultipartFile("file", "license.pdf", "application/pdf",
                new byte[]{'%', 'P', 'D', 'F'});

        assertSame(draft, controller.sellerStatus("app-1", "application-token"));
        assertSame(updated, controller.sellerUpdate("app-1", "application-token", Map.of("ownerName", "Owner")));
        assertSame(documents, controller.sellerDocuments("app-1", "application-token"));
        assertSame(updated, controller.sellerUpload("app-1", "application-token", "BUSINESS_LICENSE", file));
        assertSame(updated, controller.sellerSubmit("app-1", "application-token", Map.of("agreementAccepted", true)));

        ApiException notAccepted = assertThrows(ApiException.class, () -> controller.sellerSubmit(
                "app-1", "application-token", Map.of("agreementAccepted", false)));
        assertEquals(HttpStatus.BAD_REQUEST, notAccepted.getStatus());
        verify(submissions).submit("app-1", "SELLER", true, "application-token");
        verify(reviews).documents("app-1");
    }

    @Test
    void sellerCannotChangeDocumentsAfterSubmissionAndAdminReadsRequireAdminIdentity() throws Exception {
        when(reads.read("app-1", true, "application-token"))
                .thenReturn(Map.of("applicationId", "app-1", "status", "SUBMITTED"));
        var file = new MockMultipartFile("file", "license.pdf", "application/pdf",
                new byte[]{'%', 'P', 'D', 'F'});
        ApiException conflict = assertThrows(ApiException.class, () -> controller.sellerUpload(
                "app-1", "application-token", "BUSINESS_LICENSE", file));
        assertEquals(HttpStatus.CONFLICT, conflict.getStatus());

        var malformed = new UsernamePasswordAuthenticationToken("admin", "session",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        ApiException identity = assertThrows(ApiException.class, () -> controller.get("app-1", malformed));
        assertEquals(HttpStatus.UNAUTHORIZED, identity.getStatus());
        verifyNoInteractions(directory, submissions, statuses, reviews);
    }
}
