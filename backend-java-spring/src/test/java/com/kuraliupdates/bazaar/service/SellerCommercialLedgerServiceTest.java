package com.kuraliupdates.bazaar.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import org.mockito.ArgumentCaptor;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerCommercialLedgerServiceTest {
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private SellerCommercialLedgerService ledger;

    @Test
    void returnReversalUsesGrossOrderSubtotalAndReturnReferenceForIdempotency() {
        when(jdbc.queryForList(anyString(),any(Object[].class))).thenReturn(List.of(Map.of(
                "BASIS_AMOUNT",new BigDecimal("90.00"),
                "AMOUNT",new BigDecimal("0.90"),
                "RATE",new BigDecimal("1.00"),
                "ORDER_SUBTOTAL",new BigDecimal("100.00"))));
        when(jdbc.queryForObject(anyString(),eq(BigDecimal.class),any(Object[].class))).thenReturn(new BigDecimal("0.50"));
        when(jdbc.update(anyString(),any(Object[].class))).thenReturn(1);

        ledger.reverseCommission(Map.of("ORDER_ID","ORD-1","SELLER_ID","SELLER-1",
                "RETURN_AMOUNT",new BigDecimal("25.00")),"RET-1");

        ArgumentCaptor<Object[]> args=ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(contains("ENTRY_TYPE='REVERSAL'"),args.capture());
        assertEquals(new BigDecimal("-0.23"),args.getValue()[5]);
    }

    @Test
    void cumulativeReturnReversalsCannotExceedOriginalCommission() {
        when(jdbc.queryForList(anyString(),any(Object[].class))).thenReturn(List.of(Map.of(
                "BASIS_AMOUNT",new BigDecimal("90.00"),
                "AMOUNT",new BigDecimal("0.90"),
                "RATE",new BigDecimal("1.00"),
                "ORDER_SUBTOTAL",new BigDecimal("100.00"))));
        when(jdbc.queryForObject(anyString(),eq(BigDecimal.class),any(Object[].class))).thenReturn(new BigDecimal("0.90"));

        ledger.reverseCommission(Map.of("ORDER_ID","ORD-1","SELLER_ID","SELLER-1",
                "RETURN_AMOUNT",new BigDecimal("50.00")),"RET-2");

        verify(jdbc,never()).update(contains("ENTRY_TYPE='REVERSAL'"),any(Object[].class));
    }

    @Test
    void skipsCommissionReversalWhenNoOriginalCommissionExists() {
        when(jdbc.queryForList(anyString(),any(Object[].class))).thenReturn(List.of());

        ledger.reverseCommission(Map.of("ORDER_ID","ORD-2","SELLER_ID","SELLER-1",
                "RETURN_AMOUNT",new BigDecimal("20.00")),"RET-2");

        verify(jdbc,never()).update(anyString(),any(Object[].class));
    }
}
