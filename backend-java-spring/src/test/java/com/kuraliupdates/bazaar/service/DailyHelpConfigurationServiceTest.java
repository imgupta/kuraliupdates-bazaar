package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DailyHelpConfigurationServiceTest {
    @Mock private JdbcTemplate jdbcTemplate;

    private DailyHelpConfigurationService service() {
        return new DailyHelpConfigurationService(jdbcTemplate);
    }

    @Test
    void readsConfiguredTurnaroundBufferWithoutChangingResponseKey() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq("DAILY_HELP_TURNAROUND_MINUTES")))
                .thenReturn(25);

        assertEquals(Map.of("turnaroundBufferMinutes", 25), service().getConfiguration());
    }

    @Test
    void defaultsNullConfiguredValueToFifteenMinutes() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq("DAILY_HELP_TURNAROUND_MINUTES")))
                .thenReturn(null);

        assertEquals(Map.of("turnaroundBufferMinutes", 15), service().getConfiguration());
    }

    @Test
    void updatesConfigurationAndReturnsThePersistedValue() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq("DAILY_HELP_TURNAROUND_MINUTES")))
                .thenReturn(30);

        assertEquals(Map.of("turnaroundBufferMinutes", 30),
                service().updateConfiguration(Map.of("turnaroundBufferMinutes", 30)));

        verify(jdbcTemplate).update(contains("UPDATE KU_COMPLIANCE_CONFIG"), eq("30"));
    }

    @Test
    void rejectsNonNumericAndOutOfRangeValuesBeforeWriting() {
        DailyHelpConfigurationService service = service();

        ResponseStatusException nonNumeric = assertThrows(ResponseStatusException.class,
                () -> service.updateConfiguration(Map.of("turnaroundBufferMinutes", "30")));
        assertEquals(400, nonNumeric.getStatusCode().value());
        assertEquals("turnaroundBufferMinutes must be numeric", nonNumeric.getReason());

        ResponseStatusException belowMinimum = assertThrows(ResponseStatusException.class,
                () -> service.updateConfiguration(Map.of("turnaroundBufferMinutes", -1)));
        assertEquals(400, belowMinimum.getStatusCode().value());
        assertEquals("turnaroundBufferMinutes must be between 0 and 120", belowMinimum.getReason());

        ResponseStatusException aboveMaximum = assertThrows(ResponseStatusException.class,
                () -> service.updateConfiguration(Map.of("turnaroundBufferMinutes", 121)));
        assertEquals(400, aboveMaximum.getStatusCode().value());
        assertEquals("turnaroundBufferMinutes must be between 0 and 120", aboveMaximum.getReason());

        verify(jdbcTemplate, never()).update(anyString(), (Object[]) any());
    }

    @Test
    void preservesWholeNumberValidationForFractionalValues() {
        assertThrows(ArithmeticException.class,
                () -> service().updateConfiguration(Map.of("turnaroundBufferMinutes", 15.5)));
        verify(jdbcTemplate, never()).update(anyString(), (Object[]) any());
    }
}
