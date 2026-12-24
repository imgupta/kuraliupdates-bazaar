package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerDocumentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerDocumentControllerTest {
    @Mock private AuthService authService;
    @Mock private SellerRepository sellerRepository;
    @Mock private SellerDocumentService documents;
    @InjectMocks private SellerDocumentController controller;

    @Test
    void sellerUploadUsesAuthenticatedSellerAndDelegatesFileContent() throws Exception {
        when(authService.requireUser("seller-token")).thenReturn(UserEntity.builder().userId("user-1").build());
        when(authService.requireSessionRole("seller-token")).thenReturn("SELLER");
        when(sellerRepository.findByUserId("user-1")).thenReturn(Optional.of(SellerEntity.builder().sellerId("seller-1").build()));
        when(documents.upload(eq("seller-1"), eq("GST_CERTIFICATE"), eq("proof.pdf"),
                eq("application/pdf"), any(byte[].class))).thenReturn(Map.of(
                "success", true, "httpStatus", 201, "documentId", "doc-1"));
        var response = controller.upload("Bearer seller-token", "GST_CERTIFICATE",
                new MockMultipartFile("file", "proof.pdf", "application/pdf", "%PDF-1.7".getBytes()));
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        verify(documents).upload(eq("seller-1"), eq("GST_CERTIFICATE"), eq("proof.pdf"),
                eq("application/pdf"), any(byte[].class));
    }

    @Test
    void buyerScopedSessionCannotReadOrUploadSellerDocuments() throws Exception {
        when(authService.requireUser("seller-token")).thenReturn(UserEntity.builder().userId("user-1").build());
        when(authService.requireSessionRole("seller-token")).thenReturn("BUYER");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> controller.mine("Bearer seller-token")).getStatus());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class, () -> controller.upload(
                "Bearer seller-token", "GST_CERTIFICATE",
                new MockMultipartFile("file", "proof.pdf", "application/pdf", "%PDF-1.7".getBytes()))).getStatus());
        verifyNoInteractions(documents);
    }

    @Test
    void nonAdminCannotListOrDownloadDocuments() {
        var seller = new UsernamePasswordAuthenticationToken(
                "seller-user", "n/a", List.of(new SimpleGrantedAuthority("ROLE_SELLER")));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> controller.adminList("seller-1", seller)).getStatus());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> controller.download("seller-1", "doc-1", seller)).getStatus());
        verifyNoInteractions(documents);
    }

    @Test
    void anonymousAdminOperationsFailBeforeServiceAccess() {
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> controller.adminList("seller-1", null)).getStatus());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> controller.download("seller-1", "doc-1", null)).getStatus());
        verifyNoInteractions(documents);
    }

    private UsernamePasswordAuthenticationToken admin() {
        UserEntity user = UserEntity.builder().userId("admin-1").email("admin@example.test")
                .name("Admin").role("ADMIN").build();
        return new UsernamePasswordAuthenticationToken(user, "session",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void adminCanListSellerDocumentMetadataWithoutExposingDocumentBytes() {
        List<Map<String,Object>> metadata = List.of(Map.of("documentId", "doc-1", "scanStatus", "CLEAN"));
        when(documents.metadata("seller-1")).thenReturn(metadata);

        assertSame(metadata, controller.adminList("seller-1", admin()));

        verify(documents).metadata("seller-1");
    }

    @Test
    void adminDownloadRequiresCleanDocumentAndReturnsNoStoreNosniffAttachment() {
        byte[] bytes = "%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        var document = com.kuraliupdates.bazaar.entity.SellerDocumentEntity.builder()
                .documentId("doc-1").sellerId("seller-1").fileName("shop proof.pdf")
                .contentType("application/pdf").documentData(bytes).scanStatus("CLEAN").build();
        when(documents.findDocument("seller-1", "doc-1")).thenReturn(document);

        var response = controller.download("seller-1", "doc-1", admin());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertArrayEquals(bytes, response.getBody());
        assertEquals("application/pdf", response.getHeaders().getContentType().toString());
        assertTrue(response.getHeaders().getFirst("Content-Disposition").contains("attachment"));
        assertTrue(response.getHeaders().getFirst("Content-Disposition").contains("shop_proof.pdf"));
        assertEquals("no-store, private", response.getHeaders().getFirst("Cache-Control"));
        assertEquals("nosniff", response.getHeaders().getFirst("X-Content-Type-Options"));
        verify(documents).requireClean(document);
    }

    @Test
    void adminCanRescanAndVerifyCleanDocumentUsingStableAdminUserId() {
        Map<String,Object> scan = Map.of("success", true, "scanStatus", "CLEAN");
        Map<String,Object> verified = Map.of("success", true, "verificationStatus", "VERIFIED");
        when(documents.rescan("seller-1", "doc-1")).thenReturn(scan);
        when(documents.verify("seller-1", "doc-1", "VERIFIED", null, "admin-1")).thenReturn(verified);

        assertSame(scan, controller.rescan("seller-1", "doc-1", admin()));
        assertSame(verified, controller.verify("seller-1", "doc-1", "VERIFIED", null, admin()));

        verify(documents).rescan("seller-1", "doc-1");
        verify(documents).verify("seller-1", "doc-1", "VERIFIED", null, "admin-1");
    }

    @Test
    void verificationRejectsMalformedPrincipalBeforeServiceWrite() {
        var malformed = new UsernamePasswordAuthenticationToken(
                "admin-1", "session", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ApiException.class,
                () -> controller.verify("seller-1", "doc-1", "VERIFIED", null, malformed)).getStatus());

        verifyNoInteractions(documents);
    }

    @Test
    void missingBearerHeaderFailsBeforeSellerProfileLookup() {
        when(authService.requireUser(null)).thenThrow(new ApiException(HttpStatus.UNAUTHORIZED, "Session required"));
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ApiException.class, () -> controller.mine(null)).getStatus());
        verifyNoInteractions(sellerRepository, documents);
    }
}
