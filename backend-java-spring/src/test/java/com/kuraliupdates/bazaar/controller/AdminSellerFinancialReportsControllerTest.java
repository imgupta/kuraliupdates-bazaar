package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerFinancialReportService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminSellerFinancialReportsControllerTest {
    private final SellerFinancialReportService reports = mock(SellerFinancialReportService.class);
    private final AdminSellerFinancialReportsController controller = new AdminSellerFinancialReportsController(reports);

    @Test
    void adminReportDelegatesSelectedDateRange() {
        var admin = new UsernamePasswordAuthenticationToken("admin", "credentials",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 11, 30);
        Map<String,Object> expected = Map.of("gmv", 100, "revenue", 10);
        when(reports.summary(from, to)).thenReturn(expected);

        assertSame(expected, controller.summary(from, to, admin));
        verify(reports).summary(from, to);
    }

    @Test
    void nonAdministratorCannotReadFinancialReport() {
        var seller = new UsernamePasswordAuthenticationToken("seller", "credentials",
                List.of(new SimpleGrantedAuthority("ROLE_SELLER")));

        assertThrows(ApiException.class,
                () -> controller.summary(LocalDate.now().minusDays(1), LocalDate.now(), seller));
        verifyNoInteractions(reports);
    }

    @Test
    void invalidServiceReportRangeMapsToBadRequest() {
        var admin = new UsernamePasswordAuthenticationToken("admin", "credentials",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2027, 12, 1);
        when(reports.summary(from, to)).thenThrow(new IllegalArgumentException("Select a valid report period of up to twelve months"));

        ApiException error = assertThrows(ApiException.class, () -> controller.summary(from, to, admin));

        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, error.getStatus());
        verify(reports).summary(from, to);
    }
}
