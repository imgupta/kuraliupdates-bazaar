package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.OrderItemEntity;
import com.kuraliupdates.bazaar.entity.ProductEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.jdbc.core.JdbcTemplate;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderFinancialSnapshotServiceTest {
    @Mock private JdbcTemplate jdbc;

    @Test
    void persistsOneHeaderAndAllCalculatedComponents() {
        var product = ProductEntity.builder().productId("P-1").title("Rice").build();
        var item = OrderItemEntity.builder().itemId("I-1").product(product).quantity(2)
                .unitPrice(new BigDecimal("50.00")).totalPrice(new BigDecimal("100.00")).build();
        var seller = SellerEntity.builder().sellerId("SELLER-1").build();
        var order = OrderEntity.builder().orderId("O-1").seller(seller).placedAt(java.time.LocalDateTime.parse("2026-11-30T10:00:00")).subtotal(new BigDecimal("100.00"))
                .billDiscountAmount(new BigDecimal("5.00")).couponDiscountAmount(BigDecimal.ZERO)
                .deliveryFee(new BigDecimal("20.00")).totalAmount(new BigDecimal("115.00"))
                .items(List.of(item)).build();
        var service = new OrderFinancialSnapshotService(jdbc);

        service.capture(order);

        verify(jdbc, never()).queryForList(contains("FROM SELLER_PLATFORM_FEE_RULES"), any(Object[].class));
        verify(jdbc).update(contains("'BUYER_FEE_V1'"), any(Object[].class));
        verify(jdbc, times(5)).update(anyString(), any(Object[].class));
    }

    @Test
    void doesNotWriteAnyRowsWhenFinancialReconciliationFails() {
        var order = OrderEntity.builder().orderId("O-2").seller(SellerEntity.builder().sellerId("SELLER-1").build()).subtotal(new BigDecimal("100.00"))
                .deliveryFee(new BigDecimal("20.00")).totalAmount(new BigDecimal("121.00"))
                .items(List.of()).build();
        var service = new OrderFinancialSnapshotService(jdbc);

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class, () -> service.capture(order));

        verifyNoInteractions(jdbc);
    }
}
