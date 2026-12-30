package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BuyerFeeRemittanceTest {
    private final SingleConnectionDataSource db = new SingleConnectionDataSource("jdbc:h2:mem:;MODE=Oracle", true);
    private final JdbcTemplate jdbc = new JdbcTemplate(db);
    private final SellerBillingCreditNoteService credits = mock(SellerBillingCreditNoteService.class);
    private final SellerCommercialLedgerService ledger = new SellerCommercialLedgerService(jdbc, credits);
    private final OrderEntity order = OrderEntity.builder().orderId("O").seller(SellerEntity.builder().sellerId("S").build())
            .paymentStatus("PAID").status("DELIVERED").build();

    @BeforeEach
    void setup() {
        jdbc.execute("CREATE TABLE SELLERS (SELLER_ID VARCHAR(64) PRIMARY KEY)");
        jdbc.execute("CREATE TABLE ORDERS (ORDER_ID VARCHAR(64) PRIMARY KEY,SELLER_ID VARCHAR(64))");
        jdbc.execute("CREATE TABLE SELLER_BILLING_CREDIT_NOTES (CREDIT_NOTE_ID VARCHAR(64) PRIMARY KEY)");
        jdbc.execute("CREATE TABLE SELLER_BILLING_INVOICE_LINES (INVOICE_ID VARCHAR(64), SOURCE_ID VARCHAR(64), SOURCE_TYPE VARCHAR(24))");
        jdbc.execute("""
            CREATE TABLE ORDER_FINANCIAL_SNAPSHOTS (
              SNAPSHOT_ID VARCHAR(64) PRIMARY KEY, ORDER_ID VARCHAR(64), RULE_SET_VERSION VARCHAR(40),
              BUYER_PLATFORM_FEE NUMBER(14,2), SELLER_PLATFORM_FEE_MODEL VARCHAR(16), SELLER_PLATFORM_FEE_VALUE NUMBER,
              SELLER_PLATFORM_FEE_ACTIVE NUMBER, SELLER_PLATFORM_FEE_BASIS_AMOUNT NUMBER,
              COMMISSION_PRICING_MODEL VARCHAR(24), COMMISSION_RATE NUMBER, COMMISSION_BASIS_AMOUNT NUMBER)
            """);
        new ResourceDatabasePopulator(
                new ClassPathResource("db/migration/V64__seller_platform_fee_rules_and_order_snapshots.sql"),
                new ClassPathResource("db/migration/V80__buyer_fee_refunds.sql")).execute(db);
        jdbc.update("INSERT INTO SELLERS VALUES ('S')");
        jdbc.update("INSERT INTO ORDERS VALUES ('O','S')");
        jdbc.update("""
            INSERT INTO ORDER_FINANCIAL_SNAPSHOTS
            (SNAPSHOT_ID,ORDER_ID,RULE_SET_VERSION,BUYER_PLATFORM_FEE,SELLER_PLATFORM_FEE_ACTIVE,SELLER_PLATFORM_FEE_MODEL,SELLER_PLATFORM_FEE_VALUE)
            VALUES ('F','O','BUYER_FEE_V1',2,1,'FIXED',90)
            """);
    }

    @AfterEach
    void close() { db.destroy(); }

    private void accrue() { ledger.accrueCommission(order, LocalDateTime.now()); }

    @Test
    void onlyPaidCompletedOrdersRemitFrozenFeeOnce() {
        order.setStatus("CANCELLED");
        accrue();
        order.setStatus("DELIVERED");
        order.setPaymentStatus("PENDING_COD");
        accrue();
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_ORDER_CHARGES", Integer.class));
        order.setPaymentStatus("PAID");
        accrue();
        accrue();
        assertEquals(new BigDecimal("2.00"), jdbc.queryForObject("SELECT AMOUNT FROM SELLER_ORDER_CHARGES", BigDecimal.class).setScale(2, java.math.RoundingMode.UNNECESSARY));
    }

    @Test
    void confirmedRefundBeforeAccrualPreventsAnyCharge() {
        ledger.reverseFullBuyerFee("O", "S");
        accrue();
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_ORDER_CHARGES", Integer.class));
        verifyNoInteractions(credits);
    }

    @Test
    void unbilledFeeIsReversedOnceWithoutCreditOrHistoricalRewrite() {
        accrue();
        assertThrows(IllegalStateException.class, () -> ledger.reverseBuyerFee("O","S", BigDecimal.ONE));
        ledger.reverseBuyerFee("O","S", new BigDecimal("2"));
        ledger.reverseFullBuyerFee("O", "S");
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM BUYER_FEE_REFUNDS", Integer.class));
        assertEquals(new BigDecimal("2.00"), jdbc.queryForObject("SELECT AMOUNT FROM SELLER_ORDER_CHARGES", BigDecimal.class).setScale(2, java.math.RoundingMode.UNNECESSARY));
        verifyNoInteractions(credits);
    }

    @Test
    void billedFeeGetsExactlyOneLinkedCredit() {
        accrue();
        jdbc.update("INSERT INTO SELLER_BILLING_INVOICE_LINES VALUES ('I','F','PLATFORM_FEE')");
        jdbc.update("INSERT INTO SELLER_BILLING_CREDIT_NOTES VALUES ('CN')");
        when(credits.issue(eq("I"), eq(new BigDecimal("2.00")), anyString(), eq("BUYER_FEE_REFUND:F"), eq("SYSTEM")))
                .thenReturn(Map.of("creditNoteId", "CN"));
        ledger.reverseFullBuyerFee("O", "S");
        ledger.reverseFullBuyerFee("O", "S");
        verify(credits).issue(eq("I"), eq(new BigDecimal("2.00")), anyString(), eq("BUYER_FEE_REFUND:F"), eq("SYSTEM"));
        assertEquals("CN", jdbc.queryForObject("SELECT CREDIT_NOTE_ID FROM BUYER_FEE_REFUNDS", String.class));
    }
}
