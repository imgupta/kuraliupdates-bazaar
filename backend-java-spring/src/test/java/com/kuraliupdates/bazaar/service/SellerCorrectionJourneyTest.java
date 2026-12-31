package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Runs the real service decisions with only in-memory persistence and synthetic actors. */
class SellerCorrectionJourneyTest {
    private static final String ID = "synthetic-app";
    private static final String SHOP = "SHOP_FRONT_PHOTO";
    private static final String GST = "GST_CERTIFICATE";
    private static final String FOOD = "FSSAI_CERTIFICATE";
    private final List<Map<String,Object>> documents = new ArrayList<>();
    private final List<String> audit = new ArrayList<>();
    private String status = "IN_PROGRESS";
    private boolean converted;
    private final Map<String,Object> details = new HashMap<>(Map.of(
            "ownerName","Test Owner", "shopName","Synthetic Shop", "email","test@example.invalid",
            "phone","0000000000", "leadId","synthetic-lead", "gstNumber","test-gst", "fssaiNumber","test-food"));

    private Map<String,Object> document(Object id) {
        return documents.stream().filter(row -> id.equals(row.get("DOCUMENT_ID"))).findFirst().orElseThrow();
    }

    // Model only the persistence boundary. Unknown SQL and cross-application reads fail the test.
    private final JdbcTemplate db = mock(JdbcTemplate.class, call -> {
        Object[] args = call.getArguments();
        String sql = (String) args[0];
        if (sql.startsWith("SELECT CONFIG_VALUE")) return "true";
        if (sql.startsWith("SELECT STATUS FROM SELLER_APPLICATIONS")) {
            assertEquals(ID, args[2]);
            assertTrue(sql.endsWith("FOR UPDATE"));
            return List.of(status);
        }
        if (sql.startsWith("SELECT DOCUMENT_ID,")) {
            assertEquals(ID, args[1]);
            assertTrue(sql.endsWith("ORDER BY UPLOADED_AT DESC"));
            return List.copyOf(documents);
        }
        if (sql.startsWith("SELECT SCAN_STATUS") || sql.startsWith("SELECT FILE_NAME")) {
            assertEquals(ID, args[3]);
            var row = document(args[2]);
            if (sql.startsWith("SELECT SCAN_STATUS")) return List.of(row.get("SCAN_STATUS"));
            return List.of(Map.of("scan",row.get("SCAN_STATUS"),"data",row.get("bytes"),
                    "type","image/png","name","sample.png"));
        }
        if (sql.startsWith("INSERT INTO SELLER_APPLICATION_DOCUMENTS")) {
            assertEquals(ID, args[2]);
            documents.addFirst(new HashMap<>(Map.of("DOCUMENT_ID",args[1],"DOCUMENT_TYPE",args[3],
                    "SCAN_STATUS","QUARANTINED","VERIFICATION_STATUS","PENDING","bytes",args[7])));
        } else if (sql.contains("SET SCAN_STATUS=")) {
            document(args[3]).put("SCAN_STATUS",args[1]);
        } else if (sql.contains("SET VERIFICATION_STATUS=")) {
            assertEquals(ID,args[4]);
            document(args[3]).put("VERIFICATION_STATUS",args[1]);
            document(args[3]).put("REJECTION_REASON",args[2]);
        } else if (sql.startsWith("INSERT INTO SELLER_APPLICATION_AUDIT")) {
            assertEquals(ID,args[2]);
            audit.add(args[3] + "/" + args[4]);
        } else if (sql.startsWith("UPDATE SELLER_APPLICATIONS SET STATUS='SUBMITTED'")) {
            assertEquals(ID,args[2]);
            status = "SUBMITTED";
        } else if (sql.startsWith("UPDATE SELLER_APPLICATIONS SET STATUS=?")) {
            assertEquals(ID,args[4]);
            assertEquals(status,args[5]);
            status = (String) args[1];
        } else if (sql.startsWith("UPDATE SELLER_ONBOARDING_LEADS SET STATUS='CONVERTED'")) {
            assertEquals(ID,args[2]);
            converted = true;
        } else throw new AssertionError("Unexpected persistence operation");
        return 1;
    });

    private final SellerApplicationReadService read = mock(SellerApplicationReadService.class);
    private final SellerOnboardingLeadService leads = mock(SellerOnboardingLeadService.class);
    private final MalwareScanner scanner = mock(MalwareScanner.class);
    private final SellerApplicationReviewService review = new SellerApplicationReviewService(db,scanner);
    private final SellerApplicationSubmissionService submission = new SellerApplicationSubmissionService(db,read,leads);
    private final SellerApplicationStatusService workflow = new SellerApplicationStatusService(db,read);

    SellerCorrectionJourneyTest() {
        when(read.read(eq(ID),anyBoolean(),nullable(String.class))).thenAnswer(call ->
                Map.of("applicationId",ID,"status",status,"details",details));
        when(scanner.scan(any(byte[].class))).thenReturn(MalwareScanner.ScanResult.CLEAN);
    }

    private String upload(String type) {
        byte[] bytes = {(byte)137,80,78,71,13,10,26,10,(byte)documents.size()};
        return (String) review.upload(ID,type,"sample.png","image/png",bytes.length,bytes,"SELLER").get("documentId");
    }

    private void blocked(HttpStatus expected, Runnable action) {
        String before = status;
        int auditSize = audit.size();
        assertEquals(expected,assertThrows(ApiException.class,action::run).getStatus());
        assertEquals(before,status);
        assertEquals(auditSize,audit.size());
        assertFalse(converted);
    }

    private void approve() { workflow.changeStatus(ID,"APPROVED",null,"reviewer"); }
    private void verifyFile(String id) { review.reviewDocument(ID,id,"VERIFIED",null,"reviewer"); }
    private void submit() { submission.submit(ID,"SELLER",true,"fixture-only"); }

    @Test
    void correctionRequiresReopeningAndAllLatestEvidence() {
        String shop = upload(SHOP);
        String gst = upload(GST);
        blocked(HttpStatus.BAD_REQUEST,this::submit);
        String food = upload(FOOD);
        submit();
        verify(leads).markApplicationSubmitted("synthetic-lead","test@example.invalid","0000000000",ID);
        assertEquals("SUBMITTED",status);
        blocked(HttpStatus.CONFLICT,this::approve);
        workflow.changeStatus(ID,"UNDER_REVIEW",null,"reviewer");
        assertArrayEquals((byte[])document(shop).get("bytes"),(byte[])review.download(ID,shop).get("data"));
        blocked(HttpStatus.BAD_REQUEST,()->review.reviewDocument(ID,shop,"REJECTED","  ","reviewer"));
        review.reviewDocument(ID,shop,"REJECTED","Replace photo","reviewer");
        assertEquals("Replace photo",document(shop).get("REJECTION_REASON"));
        verifyFile(gst);
        blocked(HttpStatus.CONFLICT,()->upload(SHOP));
        blocked(HttpStatus.BAD_REQUEST,()->workflow.changeStatus(ID,"ACTION_REQUIRED",null,"reviewer"));
        workflow.changeStatus(ID,"ACTION_REQUIRED","Replace photo","reviewer");
        String replacement = upload(SHOP);
        String newerGst = upload(GST);
        assertNotEquals(shop,replacement);
        assertEquals("REJECTED",document(shop).get("VERIFICATION_STATUS"));
        workflow.changeStatus(ID,"UNDER_REVIEW",null,"reviewer");
        blocked(HttpStatus.CONFLICT,this::approve);
        verifyFile(replacement);
        verifyFile(food);
        blocked(HttpStatus.CONFLICT,this::approve);
        verifyFile(newerGst);
        approve();
        assertTrue(converted);
        assertEquals("APPROVED",status);
        assertTrue(audit.contains("reviewer/DOCUMENT_REJECTED"));
        assertEquals("reviewer/STATUS_APPROVED",audit.getLast());
    }

    @Test
    void missingLeadBlocksSubmissionEvenWithCompleteShopEvidence() {
        details.remove("leadId");
        details.remove("gstNumber");
        details.remove("fssaiNumber");
        upload(SHOP);
        blocked(HttpStatus.FORBIDDEN,this::submit);
        verifyNoInteractions(leads);
    }

    @Test
    void failedScanCannotBeDownloadedVerifiedOrSubmitted() {
        when(scanner.scan(any(byte[].class))).thenThrow(new IllegalStateException("Synthetic outage"));
        String shop = upload(SHOP);
        assertEquals("SCAN_FAILED",document(shop).get("SCAN_STATUS"));
        blocked(HttpStatus.CONFLICT,()->review.download(ID,shop));
        blocked(HttpStatus.CONFLICT,()->verifyFile(shop));
        blocked(HttpStatus.BAD_REQUEST,this::submit);
        verifyNoInteractions(leads);
    }
}
