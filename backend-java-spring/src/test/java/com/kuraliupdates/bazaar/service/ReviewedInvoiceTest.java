package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.LocalDate;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ReviewedInvoiceTest {
    private final SingleConnectionDataSource db = new SingleConnectionDataSource("jdbc:h2:mem:;MODE=Oracle", true);
    private final JdbcTemplate jdbc = new JdbcTemplate(db);
    private final SellerBillingInvoiceService service = new SellerBillingInvoiceService(jdbc);
    private final LocalDate month = LocalDate.of(2024,1,1);

    @BeforeEach void setup() {
        jdbc.execute("CREATE TABLE SELLERS(SELLER_ID VARCHAR PRIMARY KEY,STORE_NAME VARCHAR,EMAIL VARCHAR,GST_NUMBER VARCHAR)");
        jdbc.execute("CREATE TABLE SELLER_CREDIT_POLICIES(SELLER_ID VARCHAR,DUE_DAYS INT)");
        jdbc.execute("CREATE TABLE SELLER_BILLING_INVOICES(INVOICE_ID VARCHAR PRIMARY KEY,SELLER_ID VARCHAR,PERIOD_START DATE,PERIOD_END DATE,SUBTOTAL NUMBER,TAX_AMOUNT NUMBER,TOTAL_AMOUNT NUMBER,PAID_AMOUNT NUMBER,STATUS VARCHAR,DUE_DATE DATE,ISSUED_AT TIMESTAMP,UNIQUE(SELLER_ID,PERIOD_START))");
        jdbc.execute("CREATE TABLE SELLER_BILLING_INVOICE_LINES(LINE_ID VARCHAR,INVOICE_ID VARCHAR,SOURCE_TYPE VARCHAR,SOURCE_ID VARCHAR,ORDER_ID VARCHAR,DESCRIPTION VARCHAR,BASIS_AMOUNT NUMBER,RATE NUMBER,LINE_AMOUNT NUMBER,CREATED_AT TIMESTAMP,UNIQUE(SOURCE_TYPE,SOURCE_ID))");
        jdbc.execute("CREATE TABLE SELLER_BILLING_NOTICE_OUTBOX(NOTICE_ID VARCHAR,SELLER_ID VARCHAR,EVENT_TYPE VARCHAR,EVENT_REFERENCE VARCHAR,PAYLOAD_JSON VARCHAR,STATUS VARCHAR,ATTEMPTS INT,NEXT_ATTEMPT_AT TIMESTAMP,CREATED_AT TIMESTAMP)");
        jdbc.execute("CREATE TABLE SELLER_PREPAID_LEDGER(ENTRY_TYPE VARCHAR,SELLER_ID VARCHAR,AMOUNT NUMBER)");
        for (String kind : java.util.List.of("CREDIT","DEBIT"))
            jdbc.execute("CREATE TABLE SELLER_BILLING_"+kind+"_NOTES(INVOICE_ID VARCHAR,STATUS VARCHAR,AMOUNT NUMBER)");
        jdbc.execute("CREATE TABLE BUYER_FEE_REFUNDS(SNAPSHOT_ID VARCHAR)");
        jdbc.execute("CREATE TABLE ORDERS(ORDER_ID VARCHAR,E2E_RUN_ID VARCHAR)");
        jdbc.execute("CREATE TABLE SELLER_ORDER_CHARGES(CHARGE_ID VARCHAR,SELLER_ID VARCHAR,ORDER_ID VARCHAR,DESCRIPTION VARCHAR,BASIS_AMOUNT NUMBER,RATE NUMBER,AMOUNT NUMBER,CREATED_AT TIMESTAMP)");
        for (String kind : java.util.List.of("COMMISSION","DELIVERY_CHARGE"))
            jdbc.execute("CREATE TABLE SELLER_"+kind+"_LEDGER(LEDGER_ID VARCHAR,SELLER_ID VARCHAR,ORDER_ID VARCHAR,ENTRY_TYPE VARCHAR,DESCRIPTION VARCHAR,BASIS_AMOUNT NUMBER,RATE NUMBER,AMOUNT NUMBER,CREATED_AT TIMESTAMP)");
        jdbc.update("INSERT INTO SELLERS(SELLER_ID) VALUES ('S'),('T')");
        jdbc.update("INSERT INTO SELLER_COMMISSION_LEDGER VALUES ('A','S','O','COMMISSION','Fixture',100,2,2,DATE '2024-01-03')");
    }

    @AfterEach void close() { db.destroy(); }

    private String revision(String seller, LocalDate start) {
        return (String)service.previewSellerMonthly(seller,start).get("previewRevision");
    }

    private Map<String,Object> issue(String revision) {
        return new TransactionTemplate(new DataSourceTransactionManager(db))
                .execute(tx -> service.issueReviewed("S",month,revision));
    }

    @Test void reviewedOnceAndReplayed() {
        String revision = revision("S",month);
        var issued = issue(revision);
        assertEquals(true, issued.get("created"));
        var replay = issue(revision);
        assertEquals(true,replay.get("idempotentReplay"));
        assertEquals(issued.get("invoiceId"),replay.get("invoiceId"));
        for (String table : java.util.List.of("INVOICES","INVOICE_LINES","NOTICE_OUTBOX"))
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_BILLING_"+table,Integer.class));
        assertEquals(0,service.previewSellerMonthly("S",month).get("lineCount"));
    }

    @Test void rejectMissingMalformedAndChanged() {
        for (String bad : new String[]{null,"","not-a-revision"})
            assertEquals(400,assertThrows(ApiException.class,()->issue(bad)).getStatus().value());
        String original = revision("S",month);
        jdbc.update("UPDATE SELLER_COMMISSION_LEDGER SET LEDGER_ID='B'");
        for (String stale : new String[]{original,revision("T",month),revision("S",month.plusMonths(1))})
            assertEquals(409,assertThrows(ApiException.class,()->issue(stale)).getStatus().value());
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_BILLING_INVOICES",Integer.class));
    }
}
