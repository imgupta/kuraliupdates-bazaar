package com.kuraliupdates.bazaar.service;
import com.kuraliupdates.bazaar.controller.SellerPaymentController;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import com.kuraliupdates.bazaar.entity.*;
import com.kuraliupdates.bazaar.exception.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.http.HttpStatus;

// Real payment and ledger services, synthetic H2 tables and session/repository adapters.
// V49 payment and audit definitions are read from the classpath without editing Flyway SQL.
class SellerPaymentSubmissionTest {
    JdbcTemplate j;
    TransactionTemplate tx;
    SellerDirectPaymentService payments;
    SellerPaymentController controller;
    @BeforeEach void setup() throws Exception {
        var ds=new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=Oracle;DB_CLOSE_DELAY=-1");
        j=new JdbcTemplate(ds);
        tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
        j.execute("CREATE TABLE ORDERS(ORDER_ID VARCHAR(64) PRIMARY KEY,STATUS VARCHAR(40),PAYMENT_STATUS VARCHAR(40))");
        j.execute("CREATE TABLE SELLERS(SELLER_ID VARCHAR(64) PRIMARY KEY)");
        j.execute("CREATE TABLE USERS(USER_ID VARCHAR(64) PRIMARY KEY)");
        String ddl;
        try (var stream = getClass().getResourceAsStream("/db/migration/V49__seller_direct_payment_lifecycle.sql")) {
            assertNotNull(stream);
            ddl = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        for(String table:List.of("ORDER_SELLER_PAYMENTS","SELLER_PAYMENT_AUDIT")){
            int start=ddl.indexOf("CREATE TABLE "+table+" (");
            j.execute(ddl.substring(start,ddl.indexOf(';',start)));
        }
        j.execute("CREATE UNIQUE INDEX UK_KEY ON ORDER_SELLER_PAYMENTS(IDEMPOTENCY_KEY)");
        j.execute("CREATE UNIQUE INDEX UK_UTR ON ORDER_SELLER_PAYMENTS(UTR_REFERENCE)");
        j.execute("INSERT INTO USERS VALUES ('buyer')");
        j.execute("INSERT INTO SELLERS VALUES ('store')");
        j.execute("INSERT INTO ORDERS VALUES ('o','DELIVERED','PENDING_UPI')");
        j.execute("INSERT INTO ORDER_SELLER_PAYMENTS(PAYMENT_ID,ORDER_ID,SELLER_ID,BUYER_USER_ID,EXPECTED_AMOUNT,UPI_ID_SNAPSHOT,PAYEE_NAME_SNAPSHOT,PAYMENT_STATUS,EXPIRES_AT) VALUES('p','o','store','buyer',100,'synthetic@invalid','demo','AWAITING_PAYMENT',CURRENT_TIMESTAMP+INTERVAL '1' DAY)");
        j.execute("CREATE TABLE ORDER_FINANCIAL_SNAPSHOTS(ORDER_ID VARCHAR, SNAPSHOT_ID VARCHAR, RULE_SET_VERSION VARCHAR, BUYER_PLATFORM_FEE DECIMAL(12,2),SELLER_PLATFORM_FEE_MODEL VARCHAR,SELLER_PLATFORM_FEE_VALUE DECIMAL,SELLER_PLATFORM_FEE_ACTIVE INT,SELLER_PLATFORM_FEE_BASIS_AMOUNT DECIMAL,COMMISSION_PRICING_MODEL VARCHAR,COMMISSION_RATE DECIMAL,COMMISSION_BASIS_AMOUNT DECIMAL)");
        j.execute("INSERT INTO ORDER_FINANCIAL_SNAPSHOTS VALUES('o','snap','BUYER_FEE_V1',0,null,null,null,null,'COMMISSION',7,100)");
        j.execute("CREATE TABLE SELLER_ORDER_ADJUSTMENT_BATCHES(ORDER_ID VARCHAR,SELLER_ID VARCHAR,STATUS VARCHAR,ITEM_VALUE_REMOVED DECIMAL)");
        j.execute("CREATE TABLE ADMIN_ORDER_REFUNDS(ORDER_ID VARCHAR,STATUS VARCHAR,COMMISSION_REFUND_BASIS DECIMAL)");
        j.execute("CREATE TABLE SELLER_COMMISSION_LEDGER(LEDGER_ID VARCHAR,SELLER_ID VARCHAR,ORDER_ID VARCHAR,ENTRY_TYPE VARCHAR,BASIS_AMOUNT DECIMAL,RATE DECIMAL,AMOUNT DECIMAL(12,2),DESCRIPTION VARCHAR,CREATED_AT TIMESTAMP)");
        var seller=SellerEntity.builder().sellerId("store").email("seller@example.test").build();
        var repo=mock(OrderRepository.class);
        when(repo.findById("o")).thenAnswer(a->Optional.of(OrderEntity.builder().orderId("o").seller(seller)
            .status(str("SELECT STATUS FROM ORDERS")).paymentStatus(str("SELECT PAYMENT_STATUS FROM ORDERS")).build()));
        payments=new SellerDirectPaymentService(j,new UpiIntentLinkFactory(false,"upi"),repo,new SellerCommercialLedgerService(j,null));
        var auth=mock(SellerService.class);
        when(auth.getCurrentSeller("session-a")).thenReturn(seller);
        when(auth.getCurrentSeller("session-b")).thenReturn(seller);
        when(auth.getCurrentSeller("other")).thenReturn(SellerEntity.builder().sellerId("other").build());
        controller=new SellerPaymentController(auth,payments);
    }
    private String str(String sql) { return j.queryForObject(sql, String.class); }
    private int count(String table) { return j.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class); }
    void submit(String id){tx.executeWithoutResult(t->payments.submitUtr("o","buyer","buyer@example.test","SYNTH-"+id,"sample-key-"+id));}

    private String revision() {
        var row = controller.payments("Bearer session-a").getBody().get(0);
        assertFalse(row.containsKey("generation"));
        assertFalse(row.containsKey("revisionCurrency"));
        assertFalse(row.containsKey("idempotencyKey"));
        return (String) row.get("submissionRevision");
    }

    // Catch inside the transaction so noRollbackFor=ApiException cannot mask unintended writes.
    private int decide(String session, String revision, boolean confirm) {
        return tx.execute(status -> {
            try {
                return controller.decide("Bearer " + session, "p",
                        Map.of("confirm", confirm, "reason", "fixture", "submissionRevision", revision))
                        .getStatusCode().value();
            } catch (ApiException error) {
                assertFalse(error.getMessage().contains(revision));
                assertFalse(error.getMessage().contains("SYNTH-"));
                return error.getStatus().value();
            }
        });
    }

    private void unchanged(int auditRows) {
        assertEquals("AWAITING_SELLER_CONFIRMATION", str("SELECT PAYMENT_STATUS FROM ORDER_SELLER_PAYMENTS"));
        assertEquals("PENDING_UPI", str("SELECT PAYMENT_STATUS FROM ORDERS"));
        assertEquals(auditRows, count("SELLER_PAYMENT_AUDIT"));
        assertEquals(0, count("SELLER_COMMISSION_LEDGER"));
    }

    @Test void replacementRejectsStaleConfirmationAndRejection() { replacement(false); }
    @Test void sameReferenceAndTimestampStillHasANewGeneration() { replacement(true); }

    private void replacement(boolean same) {
        submit("A");
        String original = revision();
        assertTrue(original.matches("[0-9a-f]{64}"));
        var stamp = j.queryForObject("SELECT BUYER_SUBMITTED_AT FROM ORDER_SELLER_PAYMENTS", java.sql.Timestamp.class);
        assertEquals(200, decide("session-b", original, false));
        assertNull(revision());
        if (same) {
            tx.executeWithoutResult(t -> payments.submitUtr("o","buyer","buyer@example.test","SYNTH-A","sample-key-B"));
            j.update("UPDATE ORDER_SELLER_PAYMENTS SET BUYER_SUBMITTED_AT=?", stamp);
        } else {
            submit("B");
            submit("B");
        }
        String current = revision();
        assertNotEquals(original, current);
        for (boolean confirm : List.of(true,false)) {
            assertEquals(409, decide("session-a", original, confirm));
            unchanged(3);
            assertEquals(current, revision());
        }
        assertEquals(200, decide("session-b", current, true));
        assertEquals("PAYMENT_CONFIRMED", str("SELECT PAYMENT_STATUS FROM ORDER_SELLER_PAYMENTS"));
        assertEquals("PAID", str("SELECT PAYMENT_STATUS FROM ORDERS"));
        assertEquals(409, decide("session-b", current, true));
        assertEquals(4, count("SELLER_PAYMENT_AUDIT"));
        assertEquals(1, count("SELLER_COMMISSION_LEDGER"));
        assertEquals(new BigDecimal("7.00"), j.queryForObject("SELECT AMOUNT FROM SELLER_COMMISSION_LEDGER", BigDecimal.class));
    }

    @Test void amountChangeOwnershipAndExpiryAreCheckedInOrder() {
        submit("A");
        String old = revision();
        assertEquals(404, decide("other", old, true));
        unchanged(1);
        j.update("UPDATE ORDER_SELLER_PAYMENTS SET EXPECTED_AMOUNT=100.01");
        assertEquals(409, decide("session-a", old, true));
        unchanged(1);
        String current = revision();
        assertNotEquals(old, current);
        j.update("UPDATE ORDER_SELLER_PAYMENTS SET EXPIRES_AT=CURRENT_TIMESTAMP-INTERVAL '1' DAY");
        assertEquals(409, decide("session-a", old, false));
        unchanged(1);
        assertEquals(410, decide("session-a", current, true));
        assertEquals("PAYMENT_EXPIRED", str("SELECT PAYMENT_STATUS FROM ORDERS"));
        assertEquals("PAYMENT_EXPIRED", str("SELECT PAYMENT_STATUS FROM ORDER_SELLER_PAYMENTS"));
        assertEquals(1, count("SELLER_PAYMENT_AUDIT"));
        assertEquals(0, count("SELLER_COMMISSION_LEDGER"));
    }

    @Test void pendingRowWithoutAuditIsNotActionable() {
        j.update("UPDATE ORDER_SELLER_PAYMENTS SET PAYMENT_STATUS='AWAITING_SELLER_CONFIRMATION',UTR_REFERENCE='SYNTH-A',BUYER_SUBMITTED_AT=CURRENT_TIMESTAMP");
        assertNull(revision());
        assertEquals(409, decide("session-a", "a".repeat(64), true));
        unchanged(0);
    }

    @Test void corruptHistoryAndMissingSubmissionTimeDisableReview() {
        submit("A");
        String original = revision();
        j.update("UPDATE ORDER_SELLER_PAYMENTS SET BUYER_SUBMITTED_AT=NULL");
        assertNull(revision());
        assertEquals(409, decide("session-a", original, false));
        unchanged(1);
        j.update("UPDATE ORDER_SELLER_PAYMENTS SET BUYER_SUBMITTED_AT=CURRENT_TIMESTAMP");
        // Synthetic extra audit entry with no corresponding submission.
        j.update("""
                INSERT INTO SELLER_PAYMENT_AUDIT
                  (AUDIT_ID,PAYMENT_ID,SELLER_ID,ACTOR_EMAIL,ACTOR_ROLE,ACTION,PREVIOUS_STATE,NEXT_STATE)
                VALUES ('orphan','p','store','fixture','SELLER','PAYMENT_REJECTED',
                        'AWAITING_SELLER_CONFIRMATION','PAYMENT_REJECTED')
                """);
        assertNull(revision());
        assertEquals(409, decide("session-a", original, true));
        unchanged(2);
    }

    @Test void sameGenerationCannotAuthorizeChangedReference() {
        submit("A");
        String original = revision();
        j.update("UPDATE ORDER_SELLER_PAYMENTS SET UTR_REFERENCE='SYNTH-C'");
        assertNotEquals(original, revision());
        assertEquals(409, decide("session-a", original, true));
        unchanged(1);
    }

    @Test void canonicalRevisionBindsSelectionWithoutDependingOnBrowserTime() {
        var now = java.time.LocalDateTime.now();
        var expected = SellerDirectPaymentService.submissionRevision("s","p","o","SYNTH-A",BigDecimal.TEN,"INR",1L,now);
        assertNotNull(expected);
        assertEquals(expected, SellerDirectPaymentService.submissionRevision("s","p","o"," synth-a ",
                new BigDecimal("10.00"),"INR",1L,now.plusNanos(1)));
        assertNotEquals(expected, SellerDirectPaymentService.submissionRevision("x","p","o","SYNTH-A",BigDecimal.TEN,"INR",1L,now));
        assertNotEquals(expected, SellerDirectPaymentService.submissionRevision("s","x","o","SYNTH-A",BigDecimal.TEN,"INR",1L,now));
        assertNotEquals(expected, SellerDirectPaymentService.submissionRevision("s","p","x","SYNTH-A",BigDecimal.TEN,"INR",1L,now));
    }
}
