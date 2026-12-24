package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.service.SellerBillingProofService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminSellerBillingProofControllerTest {
    private final SellerBillingProofService service = mock(SellerBillingProofService.class);
    private final AdminSellerBillingProofController controller = new AdminSellerBillingProofController(service);

    private UsernamePasswordAuthenticationToken admin() {
        return new UsernamePasswordAuthenticationToken("admin@example.test", "credentials",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void listsProofMetadataOnlyForTheRequestedTopup() {
        List<Map<String,Object>> expected = List.of(Map.of("PROOF_ID", "proof-1", "FILE_NAME", "receipt.pdf"));
        when(service.listProofs("topup-1")).thenReturn(expected);

        assertSame(expected, controller.listProofs("topup-1", admin()));
        verify(service).listProofs("topup-1");
    }

    @Test
    void proofDownloadIsTopupScopedAndNeverCached() {
        when(service.loadProof("topup-1", "proof-1")).thenReturn(Map.of(
                "contentType", "application/pdf", "fileName", "receipt.pdf", "bytes", new byte[]{1, 2, 3}));

        var response = controller.downloadProof("topup-1", "proof-1", admin());

        assertArrayEquals(new byte[]{1, 2, 3}, response.getBody());
        assertEquals("application/pdf", response.getHeaders().getContentType().toString());
        assertEquals("no-store", response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
        assertTrue(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION).contains("receipt.pdf"));
        verify(service).loadProof("topup-1", "proof-1");
    }

    @Test
    void nonAdministratorCannotListOrDownloadProofs() {
        var seller = new UsernamePasswordAuthenticationToken("seller@example.test", "credentials",
                List.of(new SimpleGrantedAuthority("ROLE_SELLER")));

        assertThrows(com.kuraliupdates.bazaar.exception.ApiException.class,
                () -> controller.listProofs("topup-1", seller));
        assertThrows(com.kuraliupdates.bazaar.exception.ApiException.class,
                () -> controller.downloadProof("topup-1", "proof-1", seller));
        verifyNoInteractions(service);
    }
}
