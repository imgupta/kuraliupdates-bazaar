package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.service.SellerBillingDebitNoteService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminSellerBillingDebitNoteControllerTest {
    private final SellerBillingDebitNoteService service = mock(SellerBillingDebitNoteService.class);
    private final AdminSellerBillingDebitNoteController controller = new AdminSellerBillingDebitNoteController(service);

    private UsernamePasswordAuthenticationToken admin() {
        return new UsernamePasswordAuthenticationToken("admin@example.test", "credentials",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void debitNoteIssueDelegatesRequestAndAuthenticatedActor() {
        var actor = admin();
        var request = new AdminSellerBillingDebitNoteController.DebitNoteRequest(
                new BigDecimal("25.00"), "Commercial adjustment", "IDEMPOTENCY-KEY-001");
        Map<String,Object> expected = Map.of("debitNoteId", "DN-1", "status", "ISSUED");
        when(service.issue("INV-1", new BigDecimal("25.00"), "Commercial adjustment",
                "IDEMPOTENCY-KEY-001", "admin@example.test")).thenReturn(expected);

        assertSame(expected, controller.issue("INV-1", request, actor));
        verify(service).issue("INV-1", new BigDecimal("25.00"), "Commercial adjustment",
                "IDEMPOTENCY-KEY-001", "admin@example.test");
    }

    @Test
    void nonAdministratorCannotIssueDebitNote() {
        var seller = new UsernamePasswordAuthenticationToken("seller@example.test", "credentials",
                List.of(new SimpleGrantedAuthority("ROLE_SELLER")));

        assertThrows(com.kuraliupdates.bazaar.exception.ApiException.class, () -> controller.issue("INV-1",
                new AdminSellerBillingDebitNoteController.DebitNoteRequest(
                        new BigDecimal("25.00"), "Reason", "IDEMPOTENCY-KEY-001"), seller));
        verifyNoInteractions(service);
    }
}
