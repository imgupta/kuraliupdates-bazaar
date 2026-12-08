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
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminOrderItemServiceTest {
    @Mock private OrderRepository orders;
    @Mock private ProductRepository products;
    @Mock private JdbcTemplate jdbc;
    @InjectMocks private AdminOrderItemService service;

    @Test
    void itemQuantityUpdateAdjustsStockTotalsAndWritesEventAndNotice() {
        ProductEntity product = ProductEntity.builder().productId("P-1").title("Milk").stock(8).build();
        OrderItemEntity item = OrderItemEntity.builder().itemId("ITEM-1").product(product).quantity(2)
                .unitPrice(new BigDecimal("10.00")).totalPrice(new BigDecimal("20.00")).build();
        OrderEntity order = OrderEntity.builder().orderId("ORDER-1").status("PLACED")
                .buyerName("Buyer").buyerPhone("9876543210").buyerEmail("buyer@example.test")
                .deliveryAddress("Street").deliveryLocality("Kurali")
                .subtotal(new BigDecimal("20.00")).totalAmount(new BigDecimal("25.00"))
                .items(List.of(item)).build();
        UserEntity actor = UserEntity.builder().email("admin@example.test").build();
        when(orders.findLockedByOrderId("ORDER-1")).thenReturn(Optional.of(order));
        when(products.findLockedByProductId("P-1")).thenReturn(Optional.of(product));
        when(orders.save(order)).thenReturn(order);

        var response = service.updateItems("ORDER-1", Map.of("items",
                List.of(Map.of("itemId", "ITEM-1", "quantity", 4))), actor);

        assertEquals("ORDER-1", response.orderId());
        assertEquals(4, item.getQuantity());
        assertEquals(new BigDecimal("40.00"), item.getTotalPrice());
        assertEquals(new BigDecimal("40.00"), order.getSubtotal());
        assertEquals(new BigDecimal("45.00"), order.getTotalAmount());
        assertEquals(6, product.getStock());
        verify(products).save(product);
        verify(orders).save(order);
        verify(jdbc).update(startsWith("INSERT INTO ADMIN_ORDER_EVENTS"), any(Object[].class));
        verify(jdbc).update(startsWith("INSERT INTO ADMIN_ORDER_NOTICE_OUTBOX"), any(Object[].class));
    }

    @Test
    void itemQuantityUpdateRejectsInsufficientStockBeforeChangingOrder() {
        ProductEntity product = ProductEntity.builder().productId("P-1").title("Milk").stock(1).build();
        OrderItemEntity item = OrderItemEntity.builder().itemId("ITEM-1").product(product).quantity(2)
                .unitPrice(BigDecimal.TEN).totalPrice(new BigDecimal("20.00")).build();
        OrderEntity order = OrderEntity.builder().orderId("ORDER-1").status("PLACED")
                .subtotal(new BigDecimal("20.00")).totalAmount(new BigDecimal("20.00"))
                .items(List.of(item)).build();
        when(orders.findLockedByOrderId("ORDER-1")).thenReturn(Optional.of(order));
        when(products.findLockedByProductId("P-1")).thenReturn(Optional.of(product));

        assertThrows(ResponseStatusException.class, () -> service.updateItems("ORDER-1",
                Map.of("items", List.of(Map.of("itemId", "ITEM-1", "quantity", 4))),
                UserEntity.builder().email("admin@example.test").build()));

        assertEquals(2, item.getQuantity());
        assertEquals(new BigDecimal("20.00"), order.getSubtotal());
        verify(orders, never()).save(any());
        verifyNoInteractions(jdbc);
    }

    @Test
    void itemQuantityUpdateRejectsFractionalQuantities() {
        OrderItemEntity item = OrderItemEntity.builder().itemId("ITEM-1")
                .product(ProductEntity.builder().productId("P-1").stock(8).build())
                .quantity(2).unitPrice(BigDecimal.TEN).totalPrice(new BigDecimal("20.00")).build();
        OrderEntity order = OrderEntity.builder().orderId("ORDER-1").status("PLACED")
                .subtotal(new BigDecimal("20.00")).totalAmount(new BigDecimal("20.00"))
                .items(List.of(item)).build();
        when(orders.findLockedByOrderId("ORDER-1")).thenReturn(Optional.of(order));

        assertThrows(ResponseStatusException.class, () -> service.updateItems("ORDER-1",
                Map.of("items", List.of(Map.of("itemId", "ITEM-1", "quantity", new BigDecimal("2.5")))),
                UserEntity.builder().email("admin@example.test").build()));

        verifyNoInteractions(products, jdbc);
        verify(orders, never()).save(any());
    }

    @Test
    void itemQuantityUpdateRejectsDuplicateItemIds() {
        OrderItemEntity item = OrderItemEntity.builder().itemId("ITEM-1")
                .product(ProductEntity.builder().productId("P-1").stock(8).build())
                .quantity(2).unitPrice(BigDecimal.TEN).totalPrice(new BigDecimal("20.00")).build();
        OrderEntity order = OrderEntity.builder().orderId("ORDER-1").status("PLACED")
                .subtotal(new BigDecimal("20.00")).totalAmount(new BigDecimal("20.00"))
                .items(List.of(item)).build();
        when(orders.findLockedByOrderId("ORDER-1")).thenReturn(Optional.of(order));

        assertThrows(ResponseStatusException.class, () -> service.updateItems("ORDER-1",
                Map.of("items", List.of(
                        Map.of("itemId", "ITEM-1", "quantity", 3),
                        Map.of("itemId", "ITEM-1", "quantity", 4))),
                UserEntity.builder().email("admin@example.test").build()));

        verifyNoInteractions(products, jdbc);
        verify(orders, never()).save(any());
    }

    @Test
    void itemQuantityUpdateRejectsUnknownItemSetAndFulfilledOrders() {
        OrderEntity order = OrderEntity.builder().orderId("ORDER-1").status("DELIVERED").items(List.of()).build();
        when(orders.findLockedByOrderId("ORDER-1")).thenReturn(Optional.of(order));

        assertThrows(ResponseStatusException.class, () -> service.updateItems("ORDER-1",
                Map.of("items", List.of(Map.of("itemId", "OTHER", "quantity", 1))),
                UserEntity.builder().email("admin@example.test").build()));

        verifyNoInteractions(products, jdbc);
        verify(orders, never()).save(any());
    }
}
