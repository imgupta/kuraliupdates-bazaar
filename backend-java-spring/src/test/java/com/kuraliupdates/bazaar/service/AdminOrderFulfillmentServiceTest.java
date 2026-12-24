package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.OrderItemEntity;
import com.kuraliupdates.bazaar.entity.ProductEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import com.kuraliupdates.bazaar.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminOrderFulfillmentServiceTest {
    @Mock private OrderRepository orders;
    @Mock private ProductRepository products;
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private AdminOrderFulfillmentService service;

    @Test
    void checkoutCancellationRestoresGroupedStockAndWritesAuditEvents() {
        ProductEntity product = ProductEntity.builder().productId("P-1").title("Milk").stock(5).build();
        OrderEntity first = order("ORDER-1", "GROUP-1", "PLACED", product, 2);
        OrderEntity second = order("ORDER-2", "GROUP-1", "ACCEPTED_BY_SELLER", product, 3);
        when(orders.findById("ORDER-1")).thenReturn(Optional.of(first));
        when(orders.findLockedByCheckoutGroupId("GROUP-1")).thenReturn(List.of(first, second));
        when(products.findLockedByProductId("P-1")).thenReturn(Optional.of(product));
        UserEntity actor = UserEntity.builder().userId("ADMIN-1").email("admin@example.test").isAdmin(1).build();

        var result = service.cancel("ORDER-1", java.util.Map.of("reason", "Buyer requested"), actor);

        assertEquals("ORDER-1", result.orderId());
        assertEquals(10, product.getStock());
        assertEquals("CANCELLED", first.getStatus());
        assertEquals("CANCELLED", second.getStatus());
        verify(products).save(product);
        verify(orders).saveAll(List.of(first, second));
        verify(jdbc, times(6)).update(anyString(), any(Object[].class));
    }

    @Test
    void paidOrAssignedCheckoutCannotBeCancelledOrRestoreStock() {
        ProductEntity product = ProductEntity.builder().productId("P-1").title("Milk").stock(5).build();
        OrderEntity paid = order("ORDER-1", null, "PLACED", product, 2);
        paid.setPaymentStatus("PAID");
        when(orders.findById("ORDER-1")).thenReturn(Optional.of(paid));
        when(orders.findLockedByOrderId("ORDER-1")).thenReturn(Optional.of(paid));

        assertThrows(ResponseStatusException.class,
                () -> service.cancel("ORDER-1", null, UserEntity.builder().email("admin@example.test").build()));

        verifyNoInteractions(products);
        verify(orders, never()).saveAll(any());
        verifyNoInteractions(jdbc);
    }

    @Test
    void repeatedCancellationDoesNotRestoreStockTwice() {
        ProductEntity product = ProductEntity.builder().productId("P-1").title("Milk").stock(7).build();
        OrderEntity cancelled = order("ORDER-1", null, "CANCELLED", product, 2);
        when(orders.findById("ORDER-1")).thenReturn(Optional.of(cancelled));
        when(orders.findLockedByOrderId("ORDER-1")).thenReturn(Optional.of(cancelled));

        var result = service.cancel("ORDER-1", null, UserEntity.builder().email("admin@example.test").build());

        assertEquals("ORDER-1", result.orderId());
        assertEquals(7, product.getStock());
        verifyNoInteractions(products, jdbc);
    }

    private static OrderEntity order(String id, String groupId, String status, ProductEntity product, int quantity) {
        OrderItemEntity item = OrderItemEntity.builder().itemId("ITEM-" + id).product(product)
                .quantity(quantity).unitPrice(BigDecimal.TEN)
                .totalPrice(BigDecimal.TEN.multiply(BigDecimal.valueOf(quantity))).build();
        return OrderEntity.builder().orderId(id).checkoutGroupId(groupId).status(status)
                .paymentMethod("COD").paymentStatus("PENDING").fulfilmentStatus("PENDING")
                .buyerName("Buyer").buyerPhone("9876543210").buyerEmail("buyer@example.test")
                .deliveryAddress("Street").deliveryLocality("Kurali")
                .items(new ArrayList<>(List.of(item))).build();
    }
}
