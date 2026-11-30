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
    void returnReversalUsesNetCommissionBasisAndReturnReferenceForIdempotency() {
        when(jdbc.queryForList(anyString(),any(Object[].class))).thenReturn(List.of(Map.of(
                "BASIS_AMOUNT",new BigDecimal("90.00"),
                "AMOUNT",new BigDecimal("0.90"),
                "RATE",new BigDecimal("1.00"),
                "ORDER_COMMISSION_BASIS",new BigDecimal("80.00"))));
        when(jdbc.queryForObject(anyString(),eq(BigDecimal.class),any(Object[].class))).thenReturn(new BigDecimal("80.00"),new BigDecimal("0.50"));
        when(jdbc.update(anyString(),any(Object[].class))).thenReturn(1);

        ledger.reverseCommission(Map.of("ORDER_ID","ORD-1","SELLER_ID","SELLER-1",
                "RETURN_AMOUNT",new BigDecimal("25.00")),"RET-1");

        ArgumentCaptor<Object[]> args=ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(contains("ENTRY_TYPE='REVERSAL'"),args.capture());
        assertEquals(new BigDecimal("-0.28"),args.getValue()[5]);
    }

    @Test
    void cumulativeReturnReversalsCannotExceedOriginalCommission() {
        when(jdbc.queryForList(anyString(),any(Object[].class))).thenReturn(List.of(Map.of(
                "BASIS_AMOUNT",new BigDecimal("90.00"),
                "AMOUNT",new BigDecimal("0.90"),
                "RATE",new BigDecimal("1.00"),
                "ORDER_SUBTOTAL",new BigDecimal("100.00"))));
        when(jdbc.queryForObject(anyString(),eq(BigDecimal.class),any(Object[].class))).thenReturn(new BigDecimal("80.00"),new BigDecimal("0.90"));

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

    @Test
    void commissionAccrualUsesTheTermsAndBasisFrozenAtOrderPlacement() {
        when(jdbc.queryForList(anyString(),any(Object[].class))).thenReturn(
                List.of(Map.of("SELLER_PLATFORM_FEE_ACTIVE",0)),
                List.of(Map.of("COMMISSION_PRICING_MODEL","COMMISSION",
                        "COMMISSION_RATE",new BigDecimal("2.00"),
                        "COMMISSION_BASIS_AMOUNT",new BigDecimal("80.00"))));
        when(jdbc.update(anyString(),any(Object[].class))).thenReturn(1);
        var seller=com.kuraliupdates.bazaar.entity.SellerEntity.builder().sellerId("SELLER-1").build();
        var order=com.kuraliupdates.bazaar.entity.OrderEntity.builder().orderId("ORD-SNAPSHOT")
                .seller(seller).subtotal(new BigDecimal("100.00"))
                .billDiscountAmount(new BigDecimal("20.00")).paymentStatus("PAID").status("DELIVERED").build();

        ledger.accrueCommission(order,java.time.LocalDateTime.parse("2026-12-10T10:00:00"));

        ArgumentCaptor<Object[]> args=ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(contains("INSERT INTO SELLER_COMMISSION_LEDGER"),args.capture());
        assertEquals(new BigDecimal("80.00"),args.getValue()[3]);
        assertEquals(new BigDecimal("2.00"),args.getValue()[4]);
        assertEquals(new BigDecimal("1.60"),args.getValue()[5]);
    }

    @Test
    void percentagePlatformFeeAccrualExcludesPreviouslyCompletedUnavailableItemRefunds() {
        when(jdbc.queryForList(anyString(),any(Object[].class))).thenReturn(
                List.of(Map.of("SELLER_PLATFORM_FEE_MODEL","PERCENTAGE",
                        "SELLER_PLATFORM_FEE_VALUE",new BigDecimal("2.50"),
                        "SELLER_PLATFORM_FEE_ACTIVE",1,
                        "SELLER_PLATFORM_FEE_BASIS_AMOUNT",new BigDecimal("100.00"))),
                List.of());
        when(jdbc.queryForObject(anyString(),eq(BigDecimal.class),any(Object[].class)))
                .thenReturn(new BigDecimal("30.00"));
        when(jdbc.update(anyString(),any(Object[].class))).thenReturn(1);
        var seller=com.kuraliupdates.bazaar.entity.SellerEntity.builder().sellerId("SELLER-1").build();
        var order=com.kuraliupdates.bazaar.entity.OrderEntity.builder().orderId("ORD-FEE-REFUNDED-BEFORE-DELIVERY")
                .seller(seller).subtotal(new BigDecimal("100.00")).paymentStatus("PAID").status("DELIVERED").build();

        ledger.accrueCommission(order,java.time.LocalDateTime.parse("2026-12-10T10:00:00"));

        ArgumentCaptor<Object[]> args=ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(contains("INSERT INTO SELLER_ORDER_CHARGES"),args.capture());
        assertEquals(new BigDecimal("70.00"),args.getValue()[4]);
        assertEquals(new BigDecimal("1.75"),args.getValue()[6]);
    }

    @Test
    void firstCommissionAccrualExcludesPreviouslyCompletedUnavailableItemRefunds() {
        when(jdbc.queryForList(anyString(),any(Object[].class))).thenReturn(
                List.of(Map.of("SELLER_PLATFORM_FEE_ACTIVE",0)),
                List.of(Map.of("COMMISSION_PRICING_MODEL","COMMISSION",
                        "COMMISSION_RATE",new BigDecimal("2.00"),
                        "COMMISSION_BASIS_AMOUNT",new BigDecimal("80.00"))));
        when(jdbc.queryForObject(anyString(),eq(BigDecimal.class),any(Object[].class)))
                .thenReturn(new BigDecimal("30.00"));
        when(jdbc.update(anyString(),any(Object[].class))).thenReturn(1);
        var seller=com.kuraliupdates.bazaar.entity.SellerEntity.builder().sellerId("SELLER-1").build();
        var order=com.kuraliupdates.bazaar.entity.OrderEntity.builder().orderId("ORD-REFUNDED-BEFORE-DELIVERY")
                .seller(seller).subtotal(new BigDecimal("100.00"))
                .billDiscountAmount(new BigDecimal("20.00")).paymentStatus("PAID").status("DELIVERED").build();

        ledger.accrueCommission(order,java.time.LocalDateTime.parse("2026-12-10T10:00:00"));

        ArgumentCaptor<Object[]> args=ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(contains("INSERT INTO SELLER_COMMISSION_LEDGER"),args.capture());
        assertEquals(new BigDecimal("50.00"),args.getValue()[3]);
        assertEquals(new BigDecimal("1.00"),args.getValue()[5]);
    }

    @Test
    void platformFeeAccrualUsesTheRuleFrozenAtOrderPlacement() {
        when(jdbc.queryForList(anyString(),any(Object[].class))).thenReturn(
                List.of(Map.of("SELLER_PLATFORM_FEE_MODEL","PERCENTAGE",
                        "SELLER_PLATFORM_FEE_VALUE",new BigDecimal("2.50"),
                        "SELLER_PLATFORM_FEE_ACTIVE",1,
                        "SELLER_PLATFORM_FEE_BASIS_AMOUNT",new BigDecimal("100.00"))),
                List.of());
        when(jdbc.update(anyString(),any(Object[].class))).thenReturn(1);
        var seller=com.kuraliupdates.bazaar.entity.SellerEntity.builder().sellerId("SELLER-1").build();
        var order=com.kuraliupdates.bazaar.entity.OrderEntity.builder().orderId("ORD-FEE-SNAPSHOT")
                .seller(seller).subtotal(new BigDecimal("100.00")).paymentStatus("PAID").status("DELIVERED").build();

        ledger.accrueCommission(order,java.time.LocalDateTime.parse("2026-12-10T10:00:00"));

        ArgumentCaptor<Object[]> args=ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(contains("INSERT INTO SELLER_ORDER_CHARGES"),args.capture());
        assertEquals(new BigDecimal("2.50"),args.getValue()[6]);
    }
}
