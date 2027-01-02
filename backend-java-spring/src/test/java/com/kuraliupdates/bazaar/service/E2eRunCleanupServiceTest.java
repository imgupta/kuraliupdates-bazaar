package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.JdbcTemplate;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class E2eRunCleanupServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private E2eRunCleanupService cleanupService;

    @Test
    void refusesCleanupBeforeAnyWriteWhenTaggedOrderReferencesNonSyntheticData() {
        when(jdbc.queryForObject(
                eq("SELECT LOCK_NAME FROM E2E_CLEANUP_MUTEX WHERE LOCK_NAME = 'GLOBAL' FOR UPDATE"),
                eq(String.class))).thenReturn("GLOBAL");
        when(jdbc.queryForObject(anyString(), eq(Long.class), eq("E2E-run-123")))
                .thenReturn(1L, 0L, 0L, 0L, 0L, 0L);

        assertThrows(ApiException.class, () -> cleanupService.cleanup("E2E-run-123"));

        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void validatesDailyHelpSlotOwnershipThroughBookingIdWithoutAssumingBookingHasNoSlotId() {
        when(jdbc.queryForObject(
                eq("SELECT LOCK_NAME FROM E2E_CLEANUP_MUTEX WHERE LOCK_NAME = 'GLOBAL' FOR UPDATE"),
                eq(String.class))).thenReturn("GLOBAL");
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(0L);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(0);

        cleanupService.cleanup("E2E-run-123");

        verify(jdbc).queryForObject(
                "SELECT LOCK_NAME FROM E2E_CLEANUP_MUTEX WHERE LOCK_NAME = 'GLOBAL' FOR UPDATE",
                String.class);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbc, times(8)).queryForObject(sql.capture(), eq(Long.class), any(Object[].class));
        List<String> statements = sql.getAllValues();

        assertFalse(statements.stream().anyMatch(statement -> statement.contains("b.SLOT_ID")),
                "DAILY_HELP_BOOKINGS has no SLOT_ID column");
        assertTrue(statements.stream().anyMatch(statement -> statement.contains("s.BOOKING_ID = b.BOOKING_ID")),
                "booking preflight must locate its run-owned slot through the slot's BOOKING_ID");
        String orderPreflight = statements.stream()
                .filter(statement -> statement.contains("FROM ORDERS o"))
                .findFirst().orElseThrow();
        assertTrue(orderPreflight.contains("o.PAYMENT_STATUS"),
                "cancelled test orders are safe only when COD remains unpaid");
        assertTrue(orderPreflight.contains("o.FULFILMENT_STATUS"),
                "cancelled test orders are safe only after fulfilment is cancelled");
        assertFalse(orderPreflight.contains("OR UPPER(NVL(o.STATUS, 'UNKNOWN')) LIKE '%CANCEL%'"),
                "a correctly cancelled synthetic COD order must not be rejected solely for being cancelled");
        ArgumentCaptor<String> updateSql = ArgumentCaptor.forClass(String.class);
        verify(jdbc, atLeastOnce()).update(updateSql.capture(), any(Object[].class));
        String stockRestore = updateSql.getAllValues().stream()
                .filter(statement -> statement.contains("UPDATE PRODUCTS p"))
                .findFirst().orElseThrow();
        assertTrue(stockRestore.contains("NOT LIKE '%CANCEL%'"),
                "cleanup must not restore stock a second time after cancellation already restored it");
        assertFalse(statements.stream().anyMatch(statement -> statement.contains("b.PROFESSIONAL_ID NOT LIKE 'E2E-%'")),
                "a booking may reference the pre-provisioned staging professional; only its run-owned slot is deleted");
        assertFalse(statements.stream().anyMatch(statement -> statement.contains("o.SELLER_ID NOT LIKE 'E2E-%'")),
                "an order may reference the pre-provisioned staging seller when every order item is this run's synthetic product");
        assertFalse(statements.stream().anyMatch(statement -> statement.contains("c.SELLER_ID NOT LIKE 'E2E-%'")),
                "a negotiation chat may reference the pre-provisioned staging seller when its product is run-owned");
        assertTrue(statements.stream().anyMatch(statement -> statement.contains("b.BOOKING_ID = s.BOOKING_ID")),
                "slot preflight must reject links to bookings owned by another run");
        List<String> writes = updateSql.getAllValues();
        int financialComponentsDelete = indexOf(writes, "DELETE /*+ NO_PARALLEL */ FROM ORDER_FINANCIAL_COMPONENTS");
        int financialSnapshotsDelete = indexOf(writes, "DELETE /*+ NO_PARALLEL */ FROM ORDER_FINANCIAL_SNAPSHOTS");
        int orderItemsDelete = indexOf(writes, "DELETE /*+ NO_PARALLEL */ FROM ORDER_ITEMS");
        int ordersDelete = indexOf(writes, "DELETE /*+ NO_PARALLEL */ FROM ORDERS");
        assertTrue(financialComponentsDelete >= 0 && financialComponentsDelete < financialSnapshotsDelete
                        && financialSnapshotsDelete < orderItemsDelete && orderItemsDelete < ordersDelete,
                "guarded cleanup must delete immutable financial components and snapshots before their parent order rows");
    }


    @Test
    void cleansOnlyTheDeterministicSuspendedRollbackOwnerAfterItsSeller() {
        String runId = "E2E-run-123";
        var owner = E2eRollbackOwner.forRun(runId);
        when(jdbc.queryForObject(
                eq("SELECT LOCK_NAME FROM E2E_CLEANUP_MUTEX WHERE LOCK_NAME = 'GLOBAL' FOR UPDATE"),
                eq(String.class))).thenReturn("GLOBAL");
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(0L);
        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM USERS WHERE USER_ID = ?"),
                eq(Long.class), eq(owner.userId()))).thenReturn(1L);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(0);
        when(jdbc.update(org.mockito.ArgumentMatchers.contains("DELETE /*+ NO_PARALLEL */ FROM USERS u"),
                any(Object[].class))).thenReturn(1);

        var result = cleanupService.cleanup(runId);
        org.junit.jupiter.api.Assertions.assertEquals(1, result.syntheticOwners());
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbc, atLeastOnce()).update(sql.capture(), any(Object[].class));
        List<String> statements = sql.getAllValues();
        assertTrue(indexOf(statements, "DELETE /*+ NO_PARALLEL */ FROM SELLERS") <
                indexOf(statements, "DELETE /*+ NO_PARALLEL */ FROM USERS u"));
        assertTrue(statements.stream().anyMatch(statement -> statement.contains("FROM USERS u")
                && statement.contains("u.USER_ID = ?") && statement.contains("u.ACCOUNT_STATUS_REASON = ?")
                && statement.contains("u.ACCOUNT_STATUS = 'SUSPENDED'") && statement.contains("USER_ADDRESSES")
                && statement.contains("USER_SESSIONS") && statement.contains("DAILY_HELP_PROFESSIONALS")));
    }

    @Test
    void refusesRollbackOwnerWithUnexpectedRelationshipsBeforeAnyDelete() {
        String runId = "E2E-run-123";
        var owner = E2eRollbackOwner.forRun(runId);
        when(jdbc.queryForObject(
                eq("SELECT LOCK_NAME FROM E2E_CLEANUP_MUTEX WHERE LOCK_NAME = 'GLOBAL' FOR UPDATE"),
                eq(String.class))).thenReturn("GLOBAL");
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(0L);
        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM USERS WHERE USER_ID = ?"),
                eq(Long.class), eq(owner.userId()))).thenReturn(1L);
        when(jdbc.queryForObject(org.mockito.ArgumentMatchers.contains("FROM USERS u WHERE u.USER_ID = ?"),
                eq(Long.class), any(Object[].class))).thenReturn(1L);
        assertThrows(ApiException.class, () -> cleanupService.cleanup(runId));
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    private int indexOf(List<String> statements, String fragment) {
        for (int index = 0; index < statements.size(); index++) {
            if (statements.get(index).contains(fragment)) return index;
        }
        return -1;
    }
}
