package com.kuraliupdates.bazaar.service;

import lombok.RequiredArgsConstructor;
import com.kuraliupdates.bazaar.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SellerBillingInvoiceService {
    private final JdbcTemplate jdbc;

    @Transactional
    public Map<String,Object> generateMonthly(LocalDate periodStart) {
        validateClosedPeriod(periodStart);
        List<String> sellers = jdbc.queryForList(
            "SELECT SELLER_ID FROM SELLERS ORDER BY SELLER_ID", String.class);
        int created = 0, skipped = 0;
        List<String> invoiceIds = new ArrayList<>();
        for (String sellerId : sellers) {
            try {
                Map<String,Object> result = generateSellerMonthly(sellerId, periodStart);
                if (Boolean.TRUE.equals(result.get("created"))) {
                    created++;
                    invoiceIds.add(String.valueOf(result.get("invoiceId")));
                } else {
                    skipped++;
                }
            } catch (IllegalArgumentException noBillableSources) {
                skipped++;
            }
        }
        return Map.of("periodStart", periodStart, "periodEnd", periodStart.plusMonths(1).minusDays(1),
            "created", created, "skipped", skipped, "invoiceIds", invoiceIds);
    }

    /**
     * Read-only seller-specific invoice preview. It deliberately reads the immutable
     * billing sources and never creates an invoice, allocation, or outbox event.
     */
    @Transactional(readOnly = true)
    public Map<String,Object> previewSellerMonthly(String sellerId, LocalDate periodStart) {
        validateClosedPeriod(periodStart);
        LocalDate periodEnd = periodStart.plusMonths(1).minusDays(1);
        Map<String,Object> seller = jdbc.queryForMap(
            "SELECT SELLER_ID,STORE_NAME,EMAIL,GST_NUMBER FROM SELLERS WHERE SELLER_ID=?",
            sellerId);
        List<Map<String,Object>> lines = unbilledLines(sellerId, periodStart, periodEnd);
        BigDecimal total = lines.stream()
            .map(line -> (BigDecimal) line.get("LINE_AMOUNT"))
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
        List<Map<String,Object>> existing = jdbc.queryForList(
            "SELECT INVOICE_ID,STATUS,TOTAL_AMOUNT,ISSUED_AT FROM SELLER_BILLING_INVOICES WHERE SELLER_ID=? AND PERIOD_START=?",
            sellerId, Date.valueOf(periodStart));
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("sellerId", sellerId);
        result.put("storeName", seller.get("STORE_NAME"));
        result.put("periodStart", periodStart);
        result.put("periodEnd", periodEnd);
        result.put("currency", "INR");
        result.put("lines", lines);
        result.put("previewRevision", previewRevision(sellerId, periodStart, lines));
        result.put("lineCount", lines.size());
        result.put("subtotal", total);
        result.put("taxAmount", null);
        result.put("taxStatus", "NOT_ASSESSED_NOT_ZERO_RATED");
        result.put("totalAmount", total);
        result.put("documentType", "COMMERCIAL_STATEMENT");
        result.put("statutoryTaxInvoice", false);
        result.put("emailDelivery", "NOT_ENABLED");
        result.put("existingInvoice", existing.isEmpty() ? null : existing.get(0));
        result.put("canIssue", existing.isEmpty() && !lines.isEmpty() && total.signum() > 0);
        result.put("notice", "Preview only. No invoice, ledger allocation, tax charge, or email is created by this request.");
        return result;
    }

    // Stable across database row order. Length prefixes distinguish null and arbitrary text.
    private static String previewRevision(String sellerId, LocalDate period, List<Map<String,Object>> lines) {
        var rows = new ArrayList<String>();
        for (var line : lines) {
            var row = new StringBuilder();
            for (String field : List.of("SOURCE_TYPE","SOURCE_ID","ORDER_ID","DESCRIPTION","BASIS_AMOUNT","RATE","LINE_AMOUNT")) {
                Object value = line.get(field);
                if (value == null) row.append("-1:");
                else {
                    String text = value.toString();
                    row.append(text.length()).append(':').append(text);
                }
            }
            rows.add(row.toString());
        }
        Collections.sort(rows);
        String payload = period + ":" + sellerId.length() + ":" + sellerId + String.join("", rows);
        try {
            return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }

    /**
     * Idempotent seller-specific issuance. The seller row lock serializes this
     * operation with other billing issuance paths; the unique seller/period
     * constraint remains the final database guard.
     */
    @Transactional
    public Map<String,Object> generateSellerMonthly(String sellerId, LocalDate periodStart) {
        return issueMonthly(sellerId, periodStart, null);
    }

    @Transactional
    public Map<String,Object> issueReviewed(String sellerId, LocalDate periodStart, String revision) {
        if (revision == null || !revision.matches("[0-9a-f]{64}"))
            throw new ApiException(HttpStatus.BAD_REQUEST, "A valid statement preview is required");
        return issueMonthly(sellerId, periodStart, revision);
    }

    private Map<String,Object> issueMonthly(String sellerId, LocalDate periodStart, String revision) {
        validateClosedPeriod(periodStart);
        jdbc.queryForObject("SELECT SELLER_ID FROM SELLERS WHERE SELLER_ID=? FOR UPDATE", String.class, sellerId);
        List<Map<String,Object>> existing = jdbc.queryForList(
            "SELECT INVOICE_ID,STATUS,TOTAL_AMOUNT FROM SELLER_BILLING_INVOICES WHERE SELLER_ID=? AND PERIOD_START=?",
            sellerId, Date.valueOf(periodStart));
        if (!existing.isEmpty()) {
            Map<String,Object> prior = new LinkedHashMap<>(existing.get(0));
            prior.put("invoiceId", prior.get("INVOICE_ID"));
            prior.put("status", prior.get("STATUS"));
            prior.put("totalAmount", prior.get("TOTAL_AMOUNT"));
            prior.put("taxAmount", null);
            prior.put("taxStatus", "NOT_ASSESSED_NOT_ZERO_RATED");
            prior.put("created", false);
            prior.put("idempotentReplay", true);
            prior.put("documentType", "COMMERCIAL_STATEMENT");
            prior.put("statutoryTaxInvoice", false);
            prior.put("emailDelivery", "PENDING_NOT_SENT_PROVIDER_NOT_CONFIGURED");
            return prior;
        }
        Map<String,Object> preview = previewSellerMonthly(sellerId, periodStart);
        if (revision != null && !revision.equals(preview.get("previewRevision"))) {
            throw new ApiException(HttpStatus.CONFLICT, "Statement changed. Preview again before issuing.");
        }
        if (!Boolean.TRUE.equals(preview.get("canIssue"))) {
            throw new IllegalArgumentException("No positive unbilled charges are available for this seller and period, or an invoice already exists");
        }
        LocalDate periodEnd = periodStart.plusMonths(1).minusDays(1);
        @SuppressWarnings("unchecked")
        List<Map<String,Object>> lines = (List<Map<String,Object>>) preview.get("lines");
        BigDecimal total = (BigDecimal) preview.get("totalAmount");
        String invoiceId = "sbi-" + UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("""
            INSERT INTO SELLER_BILLING_INVOICES
            (INVOICE_ID,SELLER_ID,PERIOD_START,PERIOD_END,SUBTOTAL,TAX_AMOUNT,TOTAL_AMOUNT,PAID_AMOUNT,STATUS,DUE_DATE,ISSUED_AT)
            VALUES (?,?,?,?,?,0,?,0,'ISSUED',?,?)
            """, invoiceId, sellerId, Date.valueOf(periodStart), Date.valueOf(periodEnd),
            total, total, Date.valueOf(periodEnd.plusDays(configuredDueDays(sellerId))), now);
        for (Map<String,Object> line : lines) {
            jdbc.update("""
                INSERT INTO SELLER_BILLING_INVOICE_LINES
                (LINE_ID,INVOICE_ID,SOURCE_TYPE,SOURCE_ID,ORDER_ID,DESCRIPTION,BASIS_AMOUNT,RATE,LINE_AMOUNT,CREATED_AT)
                VALUES (?,?,?,?,?,?,?,?,?,?)
                """, "sbl-" + UUID.randomUUID(), invoiceId, line.get("SOURCE_TYPE"),
                line.get("SOURCE_ID"), line.get("ORDER_ID"), line.get("DESCRIPTION"),
                line.get("BASIS_AMOUNT"), line.get("RATE"), line.get("LINE_AMOUNT"), line.get("CREATED_AT"));
        }
        // The outbox event is durable, but no delivery worker/provider is present
        // in this repository. It must remain PENDING and must never be reported SENT.
        String payload = "{\"invoiceId\":\"" + invoiceId + "\",\"sellerId\":\"" + sellerId
            + "\",\"deliveryEnabled\":false}";
        jdbc.update("""
            INSERT INTO SELLER_BILLING_NOTICE_OUTBOX
            (NOTICE_ID,SELLER_ID,EVENT_TYPE,EVENT_REFERENCE,PAYLOAD_JSON,STATUS,ATTEMPTS,NEXT_ATTEMPT_AT,CREATED_AT)
            VALUES (?,?, 'SELLER_INVOICE_ISSUED', ?, ?, 'PENDING', 0, ?, ?)
            """, "notice-" + UUID.randomUUID(), sellerId, invoiceId, payload, now, now);
        allocateSellerPrepaid(sellerId);
        Map<String,Object> postAllocation = jdbc.queryForMap("""
            SELECT STATUS,PAID_AMOUNT,(TOTAL_AMOUNT-PAID_AMOUNT) OUTSTANDING_AMOUNT
            FROM SELLER_BILLING_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=?
            """, invoiceId, sellerId);
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("invoiceId", invoiceId);
        result.put("sellerId", sellerId);
        result.put("periodStart", periodStart);
        result.put("periodEnd", periodEnd);
        result.put("subtotal", total);
        result.put("taxAmount", null);
        result.put("taxStatus", "NOT_ASSESSED_NOT_ZERO_RATED");
        result.put("totalAmount", total);
        result.put("status", postAllocation.get("STATUS"));
        result.put("paidAmount", postAllocation.get("PAID_AMOUNT"));
        result.put("outstandingAmount", postAllocation.get("OUTSTANDING_AMOUNT"));
        result.put("created", true);
        result.put("idempotentReplay", false);
        result.put("documentType", "COMMERCIAL_STATEMENT");
        result.put("statutoryTaxInvoice", false);
        result.put("emailDelivery", "PENDING_NOT_SENT_PROVIDER_NOT_CONFIGURED");
        return result;
    }

    private List<Map<String,Object>> unbilledLines(String sellerId, LocalDate periodStart, LocalDate periodEnd) {
        Date from = Date.valueOf(periodStart);
        Date until = Date.valueOf(periodEnd.plusDays(1));
        return jdbc.queryForList("""
            SELECT 'COMMISSION' SOURCE_TYPE,L.LEDGER_ID SOURCE_ID,L.ORDER_ID,
                   L.DESCRIPTION,L.BASIS_AMOUNT,L.RATE,L.AMOUNT LINE_AMOUNT,L.CREATED_AT
            FROM SELLER_COMMISSION_LEDGER L
            WHERE L.SELLER_ID=? AND L.ENTRY_TYPE='COMMISSION' AND L.CREATED_AT>=? AND L.CREATED_AT<?
              AND NOT EXISTS (SELECT 1 FROM SELLER_BILLING_INVOICE_LINES X WHERE X.SOURCE_TYPE='COMMISSION' AND X.SOURCE_ID=L.LEDGER_ID)
            UNION ALL
            SELECT 'COMMISSION_REVERSAL',L.LEDGER_ID,L.ORDER_ID,L.DESCRIPTION,L.BASIS_AMOUNT,L.RATE,L.AMOUNT,L.CREATED_AT
            FROM SELLER_COMMISSION_LEDGER L
            WHERE L.SELLER_ID=? AND L.ENTRY_TYPE='REVERSAL' AND L.CREATED_AT>=? AND L.CREATED_AT<?
              AND NOT EXISTS (SELECT 1 FROM SELLER_BILLING_INVOICE_LINES X WHERE X.SOURCE_TYPE='COMMISSION_REVERSAL' AND X.SOURCE_ID=L.LEDGER_ID)
            UNION ALL
            SELECT 'PLATFORM_FEE',C.CHARGE_ID,C.ORDER_ID,C.DESCRIPTION,C.BASIS_AMOUNT,C.RATE,C.AMOUNT,C.CREATED_AT
            FROM SELLER_ORDER_CHARGES C
            WHERE C.SELLER_ID=? AND C.CREATED_AT>=? AND C.CREATED_AT<?
              AND NOT EXISTS (SELECT 1 FROM ORDERS O WHERE O.ORDER_ID=C.ORDER_ID AND O.E2E_RUN_ID IS NOT NULL)
              AND NOT EXISTS (SELECT 1 FROM BUYER_FEE_REFUNDS R WHERE R.SNAPSHOT_ID=C.CHARGE_ID)
              AND NOT EXISTS (SELECT 1 FROM SELLER_BILLING_INVOICE_LINES X WHERE X.SOURCE_TYPE='PLATFORM_FEE' AND X.SOURCE_ID=C.CHARGE_ID)
            UNION ALL
            SELECT 'DELIVERY_CHARGE',D.LEDGER_ID,D.ORDER_ID,D.DESCRIPTION,D.AMOUNT,NULL,D.AMOUNT,D.CREATED_AT
            FROM SELLER_DELIVERY_CHARGE_LEDGER D
            WHERE D.SELLER_ID=? AND D.ENTRY_TYPE='DELIVERY_CHARGE' AND D.CREATED_AT>=? AND D.CREATED_AT<?
              AND NOT EXISTS (SELECT 1 FROM SELLER_BILLING_INVOICE_LINES X
                              WHERE X.SOURCE_TYPE='DELIVERY_CHARGE' AND X.SOURCE_ID=D.LEDGER_ID)
            UNION ALL
            SELECT 'DELIVERY_REVERSAL',D.LEDGER_ID,D.ORDER_ID,D.DESCRIPTION,D.AMOUNT,NULL,D.AMOUNT,D.CREATED_AT
            FROM SELLER_DELIVERY_CHARGE_LEDGER D
            WHERE D.SELLER_ID=? AND D.ENTRY_TYPE='REVERSAL' AND D.CREATED_AT>=? AND D.CREATED_AT<?
              AND NOT EXISTS (SELECT 1 FROM SELLER_BILLING_INVOICE_LINES X
                              WHERE X.SOURCE_TYPE='DELIVERY_REVERSAL' AND X.SOURCE_ID=D.LEDGER_ID)
            UNION ALL
            SELECT 'RIDER_PAYOUT_ONLY',D.LEDGER_ID,D.ORDER_ID,D.DESCRIPTION,D.AMOUNT,NULL,D.AMOUNT,D.CREATED_AT
            FROM SELLER_DELIVERY_CHARGE_LEDGER D
            WHERE D.SELLER_ID=? AND D.ENTRY_TYPE='RIDER_PAYOUT_ONLY' AND D.CREATED_AT>=? AND D.CREATED_AT<?
              AND NOT EXISTS (SELECT 1 FROM SELLER_BILLING_INVOICE_LINES X
                              WHERE X.SOURCE_TYPE='RIDER_PAYOUT_ONLY' AND X.SOURCE_ID=D.LEDGER_ID)
            ORDER BY CREATED_AT
            """, sellerId, from, until, sellerId, from, until, sellerId, from, until,
                 sellerId, from, until, sellerId, from, until, sellerId, from, until);
    }

    private int configuredDueDays(String sellerId) {
        Integer configured = jdbc.queryForObject("""
            SELECT NVL((SELECT DUE_DAYS FROM SELLER_CREDIT_POLICIES WHERE SELLER_ID=?),7)
              FROM DUAL
            """, Integer.class, sellerId);
        return configured == null ? 7 : Math.max(1, Math.min(90, configured));
    }

    private void validateClosedPeriod(LocalDate periodStart) {
        if (periodStart == null || periodStart.getDayOfMonth() != 1)
            throw new IllegalArgumentException("Invoice period must start on the first day of a month");
        LocalDate periodEnd = periodStart.plusMonths(1).minusDays(1);
        if (!periodEnd.isBefore(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"))))
            throw new IllegalArgumentException("Only closed billing months can be invoiced; wait until the month has ended");
    }

    @Transactional
    public BigDecimal allocateSellerPrepaid(String sellerId) {
        // Serialize allocation for a seller so two top-ups/invoice generations cannot spend the same balance.
        jdbc.queryForObject("SELECT SELLER_ID FROM SELLERS WHERE SELLER_ID=? FOR UPDATE",String.class,sellerId);
        BigDecimal credits=amount("SELECT NVL(SUM(CASE WHEN ENTRY_TYPE='CREDIT' THEN AMOUNT ELSE 0 END),0) FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=?",sellerId);
        BigDecimal debits=amount("SELECT NVL(SUM(CASE WHEN ENTRY_TYPE='DEBIT' THEN AMOUNT ELSE 0 END),0) FROM SELLER_PREPAID_LEDGER WHERE SELLER_ID=?",sellerId);
        BigDecimal available=credits.subtract(debits).max(BigDecimal.ZERO);
        List<Map<String,Object>> invoices=jdbc.queryForList("""
            SELECT I.INVOICE_ID,I.TOTAL_AMOUNT,I.PAID_AMOUNT,
                   NVL((SELECT SUM(CN.AMOUNT) FROM SELLER_BILLING_CREDIT_NOTES CN
                        WHERE CN.INVOICE_ID=I.INVOICE_ID AND CN.STATUS='ISSUED'),0) CREDIT_NOTE_AMOUNT,
                   NVL((SELECT SUM(DN.AMOUNT) FROM SELLER_BILLING_DEBIT_NOTES DN
                        WHERE DN.INVOICE_ID=I.INVOICE_ID AND DN.STATUS='ISSUED'),0) DEBIT_NOTE_AMOUNT
            FROM SELLER_BILLING_INVOICES I
            WHERE I.SELLER_ID=? AND I.STATUS IN ('ISSUED','PARTIALLY_PAID')
            ORDER BY I.DUE_DATE,I.ISSUED_AT,I.INVOICE_ID
            FOR UPDATE OF I.PAID_AMOUNT
            """,sellerId);
        for(Map<String,Object> invoice:invoices) {
            if(available.signum()<=0) break;
            BigDecimal total=(BigDecimal)invoice.get("TOTAL_AMOUNT");
            BigDecimal paid=(BigDecimal)invoice.get("PAID_AMOUNT");
            BigDecimal creditNoteAmount=(BigDecimal)invoice.get("CREDIT_NOTE_AMOUNT");
            BigDecimal debitNoteAmount=(BigDecimal)invoice.get("DEBIT_NOTE_AMOUNT");
            BigDecimal due=total.add(debitNoteAmount).subtract(paid).subtract(creditNoteAmount).max(BigDecimal.ZERO).setScale(2,RoundingMode.HALF_UP);
            BigDecimal allocation=available.min(due).setScale(2,RoundingMode.HALF_UP);
            if(allocation.signum()<=0) continue;
            String invoiceId=String.valueOf(invoice.get("INVOICE_ID"));
            String entryId="pre-"+UUID.randomUUID();
            jdbc.update("""
                INSERT INTO SELLER_PREPAID_LEDGER
                (ENTRY_ID,SELLER_ID,ENTRY_TYPE,AMOUNT,REFERENCE_ID,DESCRIPTION,CREATED_AT,CREATED_BY)
                VALUES (?,?,'DEBIT',?,?,?,?,'SYSTEM')
                """,entryId,sellerId,allocation,"INVOICE:"+invoiceId+":"+UUID.randomUUID(),
                    "Prepaid allocation to invoice "+invoiceId,LocalDateTime.now());
            jdbc.update("""
                INSERT INTO SELLER_BILLING_ALLOCATIONS
                (ALLOCATION_ID,INVOICE_ID,SELLER_ID,PREPAID_ENTRY_ID,AMOUNT,CREATED_AT)
                VALUES (?,?,?,?,?,?)
                ""","sba-"+UUID.randomUUID(),invoiceId,sellerId,entryId,allocation,LocalDateTime.now());
            BigDecimal paidAfter=paid.add(allocation).setScale(2,RoundingMode.HALF_UP);
            String status=paidAfter.add(creditNoteAmount).compareTo(total.add(debitNoteAmount))>=0?"PAID":"PARTIALLY_PAID";
            jdbc.update("UPDATE SELLER_BILLING_INVOICES SET PAID_AMOUNT=?,STATUS=? WHERE INVOICE_ID=?",paidAfter,status,invoiceId);
            available=available.subtract(allocation);
        }
        return available.setScale(2,RoundingMode.HALF_UP);
    }


    @Transactional(readOnly=true)
    public byte[] renderInvoicePdf(String invoiceId,String sellerId) {
        Map<String,Object> invoice;
        try {
            invoice=jdbc.queryForMap("""
                SELECT I.INVOICE_ID,I.SELLER_ID,S.STORE_NAME,I.PERIOD_START,I.PERIOD_END,I.SUBTOTAL,
                       I.TAX_AMOUNT,I.TOTAL_AMOUNT,I.PAID_AMOUNT,I.DOCUMENT_TYPE,I.TAX_STATUS,
                       I.STATUTORY_ENABLED,I.ISSUER_TYPE,
                       NVL((SELECT SUM(CN.AMOUNT) FROM SELLER_BILLING_CREDIT_NOTES CN
                            WHERE CN.INVOICE_ID=I.INVOICE_ID AND CN.STATUS='ISSUED'),0) CREDIT_NOTE_AMOUNT,
                       NVL((SELECT SUM(DN.AMOUNT) FROM SELLER_BILLING_DEBIT_NOTES DN
                            WHERE DN.INVOICE_ID=I.INVOICE_ID AND DN.STATUS='ISSUED'),0) DEBIT_NOTE_AMOUNT,
                       GREATEST(0,(I.TOTAL_AMOUNT-I.PAID_AMOUNT-NVL((SELECT SUM(CN.AMOUNT) FROM SELLER_BILLING_CREDIT_NOTES CN
                            WHERE CN.INVOICE_ID=I.INVOICE_ID AND CN.STATUS='ISSUED'),0)
                         +NVL((SELECT SUM(DN.AMOUNT) FROM SELLER_BILLING_DEBIT_NOTES DN
                            WHERE DN.INVOICE_ID=I.INVOICE_ID AND DN.STATUS='ISSUED'),0))) OUTSTANDING_AMOUNT,
                       I.STATUS,I.DUE_DATE,I.ISSUED_AT
                FROM SELLER_BILLING_INVOICES I JOIN SELLERS S ON S.SELLER_ID=I.SELLER_ID
                WHERE I.INVOICE_ID=? AND I.SELLER_ID=?
                """,invoiceId,sellerId);
        } catch(org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new IllegalArgumentException("Invoice not found");
        }
        List<Map<String,Object>> lines=invoiceLines(invoiceId,sellerId);
        List<Map<String,Object>> creditNotes=jdbc.queryForList("""
            SELECT CREDIT_NOTE_ID,AMOUNT,REASON,CREATED_AT FROM SELLER_BILLING_CREDIT_NOTES
            WHERE INVOICE_ID=? AND SELLER_ID=? AND STATUS='ISSUED' ORDER BY CREATED_AT,CREDIT_NOTE_ID FETCH FIRST 5 ROWS ONLY
            """,invoiceId,sellerId);
        List<Map<String,Object>> debitNotes=jdbc.queryForList("""
            SELECT DEBIT_NOTE_ID,AMOUNT,REASON,CREATED_AT FROM SELLER_BILLING_DEBIT_NOTES
            WHERE INVOICE_ID=? AND SELLER_ID=? AND STATUS='ISSUED' ORDER BY CREATED_AT,DEBIT_NOTE_ID FETCH FIRST 5 ROWS ONLY
            """,invoiceId,sellerId);
        try(PDDocument document=new PDDocument(); ByteArrayOutputStream output=new ByteArrayOutputStream()) {
            PDPage page=new PDPage();
            document.addPage(page);
            try(PDPageContentStream stream=new PDPageContentStream(document,page)) {
                PDType1Font bold=new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
                PDType1Font regular=new PDType1Font(Standard14Fonts.FontName.HELVETICA);
                float y=750;
                y=pdfLine(stream,bold,16,50,y,"KURALIUPDATES - SELLER BILLING STATEMENT");
                y=pdfLine(stream,regular,10,50,y-8,"COMMERCIAL_STATEMENT · Tax status NOT_ASSESSED · Not a GST/tax invoice.");
                y=pdfLine(stream,bold,12,50,y-22,"Invoice: "+invoice.get("INVOICE_ID"));
                y=pdfLine(stream,regular,10,50,y-8,"Seller: "+safePdf(String.valueOf(invoice.get("STORE_NAME"))));
                y=pdfLine(stream,regular,10,50,y-6,"Period: "+invoice.get("PERIOD_START")+" to "+invoice.get("PERIOD_END"));
                y=pdfLine(stream,regular,10,50,y-6,"Due date: "+invoice.get("DUE_DATE")+"   Status: "+invoice.get("STATUS"));
                y=pdfLine(stream,bold,10,50,y-20,"Charge details");
                for(Map<String,Object> line:lines) {
                    String taxStatus=String.valueOf(line.get("TAX_STATUS"));
                    String taxDetail="CONFIGURED".equals(taxStatus)
                        ? "CGST "+line.get("CGST_AMOUNT")+" SGST "+line.get("SGST_AMOUNT")+" IGST "+line.get("IGST_AMOUNT")+" CESS "+line.get("CESS_AMOUNT")
                        : "Tax not assessed";
                    String text=String.valueOf(line.get("SOURCE_TYPE"))+" | Order "+String.valueOf(line.get("ORDER_ID"))
                        +" | INR "+line.get("LINE_AMOUNT")+" | "+taxDetail+" | "+safePdf(String.valueOf(line.get("DESCRIPTION")));
                    y=pdfLine(stream,regular,8,50,y-5,text.length()>115?text.substring(0,115):text);
                    if(y<90) break;
                }
                if (!creditNotes.isEmpty() && y > 160) {
                    y=pdfLine(stream,bold,9,50,y-12,"Linked credit notes");
                    for (Map<String,Object> note : creditNotes) {
                        String detail="Credit note "+note.get("CREDIT_NOTE_ID")+" | INR "+note.get("AMOUNT")+" | "+safePdf(String.valueOf(note.get("REASON")));
                        y=pdfLine(stream,regular,8,50,y-4,detail.length()>115?detail.substring(0,115):detail);
                        if (y<120) break;
                    }
                }
                if (!debitNotes.isEmpty() && y>160) {
                    y=pdfLine(stream,bold,9,50,y-10,"Linked debit notes");
                    for (Map<String,Object> note : debitNotes) {
                        String detail="Debit note "+note.get("DEBIT_NOTE_ID")+" | INR "+note.get("AMOUNT")+" | "+safePdf(String.valueOf(note.get("REASON")));
                        y=pdfLine(stream,regular,8,50,y-4,detail.length()>115?detail.substring(0,115):detail);
                        if (y<120) break;
                    }
                }
                y=pdfLine(stream,bold,11,50,y-18,"Subtotal: INR "+invoice.get("SUBTOTAL"));
                y=pdfLine(stream,regular,9,50,y-7,"Tax assessment: NOT ASSESSED - configuration and CA approval are pending; not zero-rated or exempt.");
                y=pdfLine(stream,bold,12,50,y-7,"Pre-tax statement total: INR "+invoice.get("TOTAL_AMOUNT"));
                y=pdfLine(stream,regular,9,50,y-7,"Credit notes: INR "+invoice.get("CREDIT_NOTE_AMOUNT")+"   Debit notes: INR "+invoice.get("DEBIT_NOTE_AMOUNT"));
                y=pdfLine(stream,regular,10,50,y-7,"Paid: INR "+invoice.get("PAID_AMOUNT")+"   Net outstanding: INR "+invoice.get("OUTSTANDING_AMOUNT"));
                pdfLine(stream,regular,8,50,40,"Customer payments are made directly to sellers; this statement records seller platform charges and verified prepaid allocations.");
            }
            document.save(output);
            return output.toByteArray();
        } catch(IOException ex) {
            throw new IllegalStateException("Unable to generate invoice PDF",ex);
        }
    }

    private float pdfLine(PDPageContentStream stream,PDType1Font font,float size,float x,float y,String text) throws IOException {
        stream.beginText();
        stream.setFont(font,size);
        stream.newLineAtOffset(x,y);
        stream.showText(safePdf(text));
        stream.endText();
        return y-size-3;
    }

    private String safePdf(String value) {
        return value==null?"":value.replaceAll("[^\\x20-\\x7E]","?");
    }

    @Transactional(readOnly = true)
    public Map<String, Object> sellerInvoiceDetail(String invoiceId, String sellerId) {
        List<Map<String, Object>> lines = invoiceLines(invoiceId, sellerId);
        if (lines.isEmpty()) {
            Integer exists = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM SELLER_BILLING_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=?",
                    Integer.class, invoiceId, sellerId);
            if (exists == null || exists == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Invoice not found");
        }
        Map<String, Object> invoice = jdbc.queryForMap("""
            SELECT I.INVOICE_ID,I.PERIOD_START,I.PERIOD_END,I.SUBTOTAL,I.TAX_AMOUNT,I.TOTAL_AMOUNT,I.PAID_AMOUNT,
                   I.DOCUMENT_TYPE,I.TAX_STATUS,I.STATUTORY_ENABLED,I.ISSUER_TYPE,
                   NVL((SELECT SUM(CN.AMOUNT) FROM SELLER_BILLING_CREDIT_NOTES CN
                        WHERE CN.INVOICE_ID=I.INVOICE_ID AND CN.STATUS='ISSUED'),0) CREDIT_NOTE_AMOUNT,
                   NVL((SELECT SUM(DN.AMOUNT) FROM SELLER_BILLING_DEBIT_NOTES DN
                        WHERE DN.INVOICE_ID=I.INVOICE_ID AND DN.STATUS='ISSUED'),0) DEBIT_NOTE_AMOUNT,
                   GREATEST(0,(I.TOTAL_AMOUNT-I.PAID_AMOUNT
                       -NVL((SELECT SUM(CN.AMOUNT) FROM SELLER_BILLING_CREDIT_NOTES CN
                             WHERE CN.INVOICE_ID=I.INVOICE_ID AND CN.STATUS='ISSUED'),0)
                       +NVL((SELECT SUM(DN.AMOUNT) FROM SELLER_BILLING_DEBIT_NOTES DN
                             WHERE DN.INVOICE_ID=I.INVOICE_ID AND DN.STATUS='ISSUED'),0))) OUTSTANDING_AMOUNT,
                   I.STATUS,I.DUE_DATE,I.ISSUED_AT
            FROM SELLER_BILLING_INVOICES I WHERE I.INVOICE_ID=? AND I.SELLER_ID=?
            """, invoiceId, sellerId);
        return Map.of("invoice", invoice, "lines", lines);
    }

    @Transactional(readOnly=true)
    public List<Map<String,Object>> sellerInvoices(String sellerId) {
        return jdbc.queryForList("""
            SELECT I.INVOICE_ID,I.PERIOD_START,I.PERIOD_END,I.SUBTOTAL,I.TAX_AMOUNT,I.TOTAL_AMOUNT,
                   I.PAID_AMOUNT,
                   NVL((SELECT SUM(CN.AMOUNT) FROM SELLER_BILLING_CREDIT_NOTES CN
                        WHERE CN.INVOICE_ID=I.INVOICE_ID AND CN.STATUS='ISSUED'),0) CREDIT_NOTE_AMOUNT,
                   NVL((SELECT SUM(DN.AMOUNT) FROM SELLER_BILLING_DEBIT_NOTES DN
                        WHERE DN.INVOICE_ID=I.INVOICE_ID AND DN.STATUS='ISSUED'),0) DEBIT_NOTE_AMOUNT,
                   GREATEST(0,(I.TOTAL_AMOUNT-I.PAID_AMOUNT-NVL((SELECT SUM(CN.AMOUNT) FROM SELLER_BILLING_CREDIT_NOTES CN
                        WHERE CN.INVOICE_ID=I.INVOICE_ID AND CN.STATUS='ISSUED'),0)
                     +NVL((SELECT SUM(DN.AMOUNT) FROM SELLER_BILLING_DEBIT_NOTES DN
                        WHERE DN.INVOICE_ID=I.INVOICE_ID AND DN.STATUS='ISSUED'),0))) OUTSTANDING_AMOUNT,
                   I.DOCUMENT_TYPE,I.TAX_STATUS,I.STATUTORY_ENABLED,I.ISSUER_TYPE,
                   I.STATUS,I.DUE_DATE,I.ISSUED_AT
            FROM SELLER_BILLING_INVOICES I WHERE I.SELLER_ID=?
            ORDER BY I.PERIOD_START DESC
            """,sellerId);
    }

    @Transactional(readOnly=true)
    public List<Map<String,Object>> invoiceLines(String invoiceId,String sellerId) {
        return jdbc.queryForList("""
            SELECT L.SOURCE_TYPE,L.SOURCE_ID,L.ORDER_ID,L.DESCRIPTION,L.BASIS_AMOUNT,L.RATE,L.LINE_AMOUNT,
                   L.TAX_CATEGORY_CODE,L.TAX_STATUS,L.TAXABLE_BASIS_AMOUNT,L.CGST_AMOUNT,
                   L.SGST_AMOUNT,L.IGST_AMOUNT,L.CESS_AMOUNT,L.TAX_RULE_ID
            FROM SELLER_BILLING_INVOICE_LINES L JOIN SELLER_BILLING_INVOICES I ON I.INVOICE_ID=L.INVOICE_ID
            WHERE L.INVOICE_ID=? AND I.SELLER_ID=? ORDER BY L.CREATED_AT
            """,invoiceId,sellerId);
    }

    private BigDecimal amount(String sql,String sellerId) {
        BigDecimal result=jdbc.queryForObject(sql,BigDecimal.class,sellerId);
        return result==null?BigDecimal.ZERO:result;
    }
}
