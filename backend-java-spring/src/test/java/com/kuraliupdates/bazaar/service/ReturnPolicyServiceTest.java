package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReturnPolicyServiceTest {
    @Mock private JdbcTemplate jdbc;

    @Test
    void listReturnsPoliciesInCategoryOrder() {
        List<Map<String, Object>> rows = List.of(Map.of("category", "*", "returnable", 1));
        when(jdbc.queryForList(contains("ORDER BY CATEGORY"))).thenReturn(rows);

        assertSame(rows, new ReturnPolicyService(jdbc).list());
        verify(jdbc).queryForList(contains("ORDER BY CATEGORY"));
    }

    @Test
    void createsPolicyAndAppendsCreationEvent() {
        when(jdbc.queryForList(contains("WHERE CATEGORY=?"), eq("PRODUCT:FOOD")))
                .thenReturn(List.of());
        Map<String, Object> saved = Map.of("category", "PRODUCT:FOOD", "returnable", 1, "returnWindowDays", 7);
        when(jdbc.queryForMap(contains("WHERE CATEGORY=?"), eq("PRODUCT:FOOD"))).thenReturn(saved);

        Map<String, Object> result = new ReturnPolicyService(jdbc).update(
                Map.of("category", "product:food", "returnable", true, "returnWindowDays", 7), "root-admin");

        assertSame(saved, result);
        verify(jdbc).update(startsWith("INSERT INTO KU_RETURN_POLICIES"), eq("PRODUCT:FOOD"), eq(1), eq(7), eq("root-admin"));
        verify(jdbc).update(startsWith("INSERT INTO KU_RETURN_POLICY_EVENTS"),
                anyString(), eq("PRODUCT:FOOD"), isNull(), eq(1), isNull(), eq(7), eq("root-admin"));
    }

    @Test
    void updatesExistingPolicyAndPreservesPreviousValuesInEvent() {
        when(jdbc.queryForList(contains("WHERE CATEGORY=?"), eq("GROCERY")))
                .thenReturn(List.of(Map.of("IS_RETURNABLE", 1, "RETURN_WINDOW_DAYS", 14)));
        when(jdbc.queryForMap(contains("WHERE CATEGORY=?"), eq("GROCERY")))
                .thenReturn(Map.of("category", "GROCERY", "returnable", 0, "returnWindowDays", 0));

        new ReturnPolicyService(jdbc).update(
                Map.of("category", "grocery", "returnable", false, "returnWindowDays", 0), "root-admin");

        verify(jdbc).update(startsWith("UPDATE KU_RETURN_POLICIES"), eq(0), eq(0), eq("root-admin"), eq("GROCERY"));
        verify(jdbc).update(startsWith("INSERT INTO KU_RETURN_POLICY_EVENTS"),
                anyString(), eq("GROCERY"), eq(1), eq(0), eq(14), eq(0), eq("root-admin"));
    }

    @Test
    void rejectsInvalidCategoryBeforeDatabaseAccess() {
        ApiException error = assertThrows(ApiException.class, () -> new ReturnPolicyService(jdbc).update(
                Map.of("category", "invalid!category", "returnable", true, "returnWindowDays", 7), "root-admin"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(jdbc);
    }

    @Test
    void rejectsInvalidReturnabilityAndWindowValuesBeforeDatabaseAccess() {
        ReturnPolicyService service = new ReturnPolicyService(jdbc);
        assertThrows(ApiException.class, () -> service.update(
                Map.of("category", "GROCERY", "returnable", "true", "returnWindowDays", 7), "root-admin"));
        assertThrows(ApiException.class, () -> service.update(
                Map.of("category", "GROCERY", "returnable", true, "returnWindowDays", 7.5), "root-admin"));
        assertThrows(ApiException.class, () -> service.update(
                Map.of("category", "GROCERY", "returnable", true, "returnWindowDays", 0), "root-admin"));
        assertThrows(ApiException.class, () -> service.update(
                Map.of("category", "GROCERY", "returnable", false, "returnWindowDays", 91), "root-admin"));
        verifyNoInteractions(jdbc);
    }
}
