package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.AdminFinancialConfigurationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminFinancialConfigurationControllerTest {
    @Mock private AdminFinancialConfigurationService configuration;
    @Mock private Authentication actor;
    @InjectMocks private AdminFinancialConfigurationController controller;

    @Test
    void administratorDeliveryCommissionRequestDelegatesUnmodifiedBodyToService() {
        when(actor.isAuthenticated()).thenReturn(true);
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))).when(actor).getAuthorities();
        Map<String,Object> request = Map.of("rate", "2.5", "changeReason", "Reviewed",
                "evidenceReference", "FIN-REF-001");
        Map<String,Object> expected = Map.of("status", "CONFIGURED", "rate", "2.5");
        when(configuration.configureDeliveryCommission(request, actor)).thenReturn(expected);

        assertSame(expected, controller.configureDeliveryCommission(request, actor));
        verify(configuration).configureDeliveryCommission(request, actor);
    }

    @Test
    void nonAdministratorCannotConfigureDeliveryCommission() {
        when(actor.isAuthenticated()).thenReturn(true);
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_SELLER"))).when(actor).getAuthorities();

        assertThrows(ApiException.class, () -> controller.configureDeliveryCommission(
                Map.of("rate", "2.5", "changeReason", "Reviewed", "evidenceReference", "FIN-REF-001"), actor));
        verifyNoInteractions(configuration);
    }

    @Test
    void unauthenticatedActorCannotReadFinancialConfiguration() {
        when(actor.isAuthenticated()).thenReturn(false);

        assertThrows(ApiException.class, () -> controller.list(actor));
        verifyNoInteractions(configuration);
    }

    @Test
    void administratorCanReadFinancialConfiguration() {
        when(actor.isAuthenticated()).thenReturn(true);
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))).when(actor).getAuthorities();
        Map<String,Object> expected = Map.of("taxRules", List.of());
        when(configuration.list()).thenReturn(expected);

        assertSame(expected, controller.list(actor));
        verify(configuration).list();
    }
}
