package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerReturnServiceRefundGuardTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private DeliveryAgentRepository agents;
    @Mock private SellerCommercialLedgerService ledger;
    @InjectMocks private SellerReturnService service;

    @Test
    void blocksSellerReturnWhenAdminRefundIsAlreadyRequestedOrProcessed() {
        when(jdbc.queryForMap(contains("FROM ORDERS"), any(Object[].class))).thenReturn(Map.of(
            "ORDER_ID","order-1","SELLER_ID","seller-1","BUYER_USER_ID","buyer-1",
            "STATUS","DELIVERED","PAYMENT_METHOD","UPI","PAYMENT_STATUS","PAID",
            "DELIVERED_AT",Timestamp.valueOf("2026-11-20 10:00:00"),
            "SUBTOTAL",new BigDecimal("100.00"),
            "BILL_DISCOUNT_AMOUNT",BigDecimal.ZERO,
            "COUPON_DISCOUNT_AMOUNT",BigDecimal.ZERO));
        when(jdbc.queryForObject(contains("FROM ADMIN_ORDER_REFUNDS"),eq(Integer.class),any(Object[].class)))
            .thenReturn(1);
        UserEntity buyer=UserEntity.builder().userId("buyer-1").build();

        assertThrows(ApiException.class,
            () -> service.request("order-1","item-1",1,"Damaged item",buyer));

        verify(jdbc,never()).update(anyString(),any(Object[].class));
        verifyNoInteractions(agents,ledger);
    }
}
