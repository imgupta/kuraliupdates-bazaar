package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SplitRefundTest {
    private JdbcTemplate db;
    private Consumer<String> process;
    private final SellerCommercialLedgerService ledger = mock(SellerCommercialLedgerService.class);

    @org.junit.jupiter.api.BeforeEach
    void setup() {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:" + java.util.UUID.randomUUID() + ";MODE=Oracle;DB_CLOSE_DELAY=-1");
        var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        db = new JdbcTemplate(ds);
        db.execute("CREATE TABLE ORDERS(ORDER_ID VARCHAR PRIMARY KEY)");
        db.execute("INSERT INTO ORDERS VALUES ('o')");
        db.execute("""
                CREATE TABLE ADMIN_ORDER_REFUNDS(REFUND_ID VARCHAR PRIMARY KEY, ORDER_ID VARCHAR,
                STATUS VARCHAR, AMOUNT DECIMAL(12,2), COMMISSION_REFUND_BASIS DECIMAL(12,2),
                TRANSACTION_REFERENCE VARCHAR, PROCESSED_BY VARCHAR, PROCESSED_AT TIMESTAMP)
                """);
        db.execute("""
                INSERT INTO ADMIN_ORDER_REFUNDS(REFUND_ID,ORDER_ID,STATUS,AMOUNT,COMMISSION_REFUND_BASIS)
                VALUES ('a','o','REQUESTED',99.99,0),('b','o','REQUESTED',0.01,0),
                       ('other','x','PROCESSED',0.01,0)
                """);
        db.execute("CREATE TABLE ADMIN_ORDER_EVENTS(EVENT_ID VARCHAR,ORDER_ID VARCHAR,EVENT_TYPE VARCHAR,DETAILS VARCHAR,ACTOR_EMAIL VARCHAR,OCCURRED_AT TIMESTAMP)");
        db.execute("CREATE TABLE ADMIN_ORDER_NOTICE_OUTBOX(NOTICE_ID VARCHAR,ORDER_ID VARCHAR,RECIPIENT_EMAIL VARCHAR,RECIPIENT_PHONE VARCHAR,EVENT_TYPE VARCHAR,MESSAGE_TEXT VARCHAR,DELIVERY_STATUS VARCHAR,CREATED_AT TIMESTAMP)");
        var orders = mock(OrderRepository.class);
        var order = mock(OrderEntity.class, RETURNS_DEEP_STUBS);
        when(orders.findById("o")).thenReturn(Optional.of(order));
        when(order.getOrderId()).thenReturn("o");
        when(order.getSeller().getSellerId()).thenReturn("s");
        when(order.getTotalAmount()).thenReturn(new BigDecimal("100"));
        var service = new AdminOrderRefundService(orders, db, ledger);
        process = id -> tx.executeWithoutResult(status ->
                service.markRefundProcessed("o", id, Map.of("transactionReference", "ref-" + id), mock(UserEntity.class)));
    }

    @Test
    void concurrentDistinctRowsReconcileOnce() throws Exception {
        var start = new java.util.concurrent.CyclicBarrier(2);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> { start.await(5, java.util.concurrent.TimeUnit.SECONDS); process.accept("a"); return true; });
            var second = pool.submit(() -> { start.await(5, java.util.concurrent.TimeUnit.SECONDS); process.accept("b"); return true; });
            assertTrue(first.get(10, java.util.concurrent.TimeUnit.SECONDS));
            assertTrue(second.get(10, java.util.concurrent.TimeUnit.SECONDS));
        }
        verify(ledger).reverseFullBuyerFee("o", "s");
        assertEquals(2, db.queryForObject("SELECT COUNT(*) FROM ADMIN_ORDER_REFUNDS WHERE ORDER_ID='o' AND STATUS='PROCESSED'", Integer.class));
        assertEquals(2, db.queryForObject("SELECT COUNT(*) FROM ADMIN_ORDER_EVENTS", Integer.class));
    }

    @Test
    void reverseOnlyWhenLastPaisaProcessedAndNeverAgain() {
        process.accept("a");
        verifyNoInteractions(ledger);
        doThrow(new IllegalStateException("ledger unavailable")).doNothing().when(ledger).reverseFullBuyerFee("o", "s");
        assertThrows(IllegalStateException.class, () -> process.accept("b"));
        assertEquals("REQUESTED", db.queryForObject("SELECT STATUS FROM ADMIN_ORDER_REFUNDS WHERE REFUND_ID='b'", String.class));
        clearInvocations(ledger);
        process.accept("b");
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> process.accept("b")).getStatusCode().value());
        verify(ledger).reverseFullBuyerFee("o", "s");
        assertEquals(2, db.queryForObject("SELECT COUNT(*) FROM ADMIN_ORDER_NOTICE_OUTBOX", Integer.class));
    }
}
