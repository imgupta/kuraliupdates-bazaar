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
