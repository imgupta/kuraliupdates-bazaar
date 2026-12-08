package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerDocumentService;
import org.junit.jupiter.api.BeforeEach;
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

    private final UsernamePasswordAuthenticationToken admin = new UsernamePasswordAuthenticationToken(
            "unit-admin", "n/a", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

    @BeforeEach
    void setUp() {
        when(authService.requireUser("seller-token")).thenReturn(UserEntity.builder().userId("user-1").build());
        when(authService.requireSessionRole("seller-token")).thenReturn("SELLER");
        when(sellerRepository.findByUserId("user-1")).thenReturn(Optional.of(SellerEntity.builder().sellerId("seller-1").build()));
    }

    @Test
    void sellerUploadUsesAuthenticatedSellerAndDelegatesFileContent() throws Exception {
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

    @Test
    void missingBearerHeaderFailsBeforeSellerProfileLookup() {
        when(authService.requireUser(null)).thenThrow(new ApiException(HttpStatus.UNAUTHORIZED, "Session required"));
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ApiException.class, () -> controller.mine(null)).getStatus());
        verifyNoInteractions(sellerRepository, documents);
    }
}
