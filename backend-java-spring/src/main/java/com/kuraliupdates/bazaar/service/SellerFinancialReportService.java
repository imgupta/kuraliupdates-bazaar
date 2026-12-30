package com.kuraliupdates.bazaar.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SellerFinancialReportService {
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public Map<String,Object> summary(LocalDate from, LocalDate to) {
        validate(from, to);
        Date start = Date.valueOf(from);
        Date endExclusive = Date.valueOf(to.plusDays(1));
        Map<String,Object> orders = jdbc.queryForMap("""
            SELECT COUNT(*) ORDER_COUNT,
                   SUM(CASE WHEN F.SNAPSHOT_ID IS NULL THEN 1 ELSE 0 END) LEGACY_ORDERS_WITHOUT_SNAPSHOT,
                   COUNT(F.SNAPSHOT_ID) SNAPSHOT_ORDER_COUNT,
                   NVL(SUM(F.PRODUCT_SUBTOTAL),0) PRODUCT_GMV,
                   NVL(SUM(F.BILL_DISCOUNT_AMOUNT + F.COUPON_DISCOUNT_AMOUNT),0) DISCOUNTS,
                   NVL(SUM(F.BUYER_DELIVERY_FEE),0) BUYER_DELIVERY_FEES,
                   NVL(SUM(F.BUYER_PLATFORM_FEE),0) BUYER_PLATFORM_FEES,
                   SUM(CASE WHEN F.TAX_STATUS='CONFIGURED' THEN 0 ELSE 1 END) TAX_UNASSESSED_ORDERS,
                   SUM(CASE WHEN F.DELIVERY_SUPPLIER_MODEL='UNRESOLVED' OR F.SNAPSHOT_ID IS NULL THEN 1 ELSE 0 END) DELIVERY_UNRESOLVED_ORDERS
            FROM ORDERS O LEFT JOIN ORDER_FINANCIAL_SNAPSHOTS F ON F.ORDER_ID=O.ORDER_ID
            WHERE O.PLACED_AT>=? AND O.PLACED_AT<?
            """, start, endExclusive);

        Map<String,Object> ledger = jdbc.queryForMap("""
            SELECT NVL(SUM(CASE WHEN ENTRY_TYPE IN ('COMMISSION','REVERSAL') THEN AMOUNT ELSE 0 END),0) COMMISSION_NET,
                   NVL(SUM(CASE WHEN ENTRY_TYPE='COMMISSION' THEN AMOUNT ELSE 0 END),0) COMMISSION_ACCRUED,
                   NVL(SUM(CASE WHEN ENTRY_TYPE='REVERSAL' THEN -AMOUNT ELSE 0 END),0) COMMISSION_REVERSED
            FROM SELLER_COMMISSION_LEDGER WHERE CREATED_AT>=? AND CREATED_AT<?
            """, start, endExclusive);

        Map<String,Object> sellerFees = jdbc.queryForMap("""
            SELECT A.SELLER_PLATFORM_FEE_CHARGES,A.BUYER_FEE_ACCRUED,R.BUYER_FEE_REVERSED
              FROM (SELECT NVL(SUM(CASE WHEN F.SNAPSHOT_ID IS NULL THEN C.AMOUNT ELSE 0 END),0) SELLER_PLATFORM_FEE_CHARGES,
                           NVL(SUM(CASE WHEN F.SNAPSHOT_ID IS NOT NULL THEN C.AMOUNT ELSE 0 END),0) BUYER_FEE_ACCRUED
                      FROM SELLER_ORDER_CHARGES C
                      LEFT JOIN ORDER_FINANCIAL_SNAPSHOTS F ON F.SNAPSHOT_ID=C.CHARGE_ID
                     WHERE C.CREATED_AT>=? AND C.CREATED_AT<?) A
              CROSS JOIN (SELECT NVL(SUM(B.AMOUNT),0) BUYER_FEE_REVERSED
                            FROM BUYER_FEE_REFUNDS RF JOIN SELLER_ORDER_CHARGES B ON B.CHARGE_ID=RF.SNAPSHOT_ID
                           WHERE RF.CONFIRMED_AT>=? AND RF.CONFIRMED_AT<?) R
            """, start, endExclusive, start, endExclusive);

        List<Map<String,Object>> taxComponents = jdbc.queryForList("""
            SELECT C.COMPONENT_TYPE,
                   NVL(SUM(CASE WHEN C.TAX_STATUS='CONFIGURED' THEN C.TAX_AMOUNT ELSE 0 END),0) CONFIGURED_TAX_AMOUNT,
                   SUM(CASE WHEN C.TAX_STATUS IN ('UNCONFIGURED','REVIEW_REQUIRED') THEN 1 ELSE 0 END) UNASSESSED_COMPONENTS,
                   SUM(CASE WHEN C.TAX_STATUS='NOT_APPLICABLE' THEN 1 ELSE 0 END) NOT_APPLICABLE_COMPONENTS
            FROM ORDER_FINANCIAL_COMPONENTS C
            JOIN ORDERS O ON O.ORDER_ID=C.ORDER_ID
            WHERE O.PLACED_AT>=? AND O.PLACED_AT<?
              AND C.COMPONENT_TYPE IN ('PRODUCT_GST','COMMISSION_GST','BUYER_SERVICE_GST','SELLER_PLATFORM_FEE_GST','BUYER_DELIVERY_FEE')
            GROUP BY C.COMPONENT_TYPE
            ORDER BY C.COMPONENT_TYPE
            """, start, endExclusive);

        Map<String,Object> invoices = jdbc.queryForMap("""
            SELECT NVL(SUM(I.TOTAL_AMOUNT),0) INVOICED_GROSS,
                   NVL(SUM(I.PAID_AMOUNT),0) INVOICE_PAID,
                   NVL(SUM(GREATEST(I.TOTAL_AMOUNT-I.PAID_AMOUNT-NVL(CN.CREDIT_AMOUNT,0)
                       +NVL(DN.DEBIT_AMOUNT,0),0)),0) OUTSTANDING,
                   COUNT(I.INVOICE_ID) INVOICE_COUNT
            FROM SELLER_BILLING_INVOICES I
            LEFT JOIN (SELECT INVOICE_ID,SUM(AMOUNT) CREDIT_AMOUNT
                       FROM SELLER_BILLING_CREDIT_NOTES WHERE STATUS='ISSUED' GROUP BY INVOICE_ID) CN
              ON CN.INVOICE_ID=I.INVOICE_ID
            LEFT JOIN (SELECT INVOICE_ID,SUM(AMOUNT) DEBIT_AMOUNT
                       FROM SELLER_BILLING_DEBIT_NOTES WHERE STATUS='ISSUED' GROUP BY INVOICE_ID) DN
              ON DN.INVOICE_ID=I.INVOICE_ID
            WHERE I.ISSUED_AT>=? AND I.ISSUED_AT<?
            """, start, endExclusive);

        Map<String,Object> creditNotes = jdbc.queryForMap("""
            SELECT NVL(SUM(AMOUNT),0) CREDIT_NOTES_ISSUED,
                   COUNT(*) CREDIT_NOTE_COUNT
            FROM SELLER_BILLING_CREDIT_NOTES
            WHERE STATUS='ISSUED' AND CREATED_AT>=? AND CREATED_AT<?
            """, start, endExclusive);

        Map<String,Object> prepaid = jdbc.queryForMap("""
            SELECT NVL((SELECT SUM(L.AMOUNT) FROM SELLER_PREPAID_LEDGER L
                            JOIN SELLER_PREPAID_TOPUPS T ON T.TOPUP_ID=L.TOPUP_ID
                            WHERE L.ENTRY_TYPE='CREDIT' AND T.STATUS='VERIFIED'
                              AND L.CREATED_AT>=? AND L.CREATED_AT<?),0) VERIFIED_PREPAID_RECEIPTS,
                   NVL((SELECT SUM(A.AMOUNT) FROM SELLER_BILLING_ALLOCATIONS A
                            WHERE A.CREATED_AT>=? AND A.CREATED_AT<?),0) PREPAID_ALLOCATED,
                   NVL((SELECT SUM(L.AMOUNT) FROM SELLER_PREPAID_LEDGER L
                            WHERE L.ENTRY_TYPE='CREDIT' AND L.REFERENCE_ID LIKE 'CREDIT_NOTE:%'
                              AND L.CREATED_AT>=? AND L.CREATED_AT<?),0) PREPAID_RESTORED
            FROM DUAL
            """, start, endExclusive, start, endExclusive, start, endExclusive);

        Map<String,Object> refunds = jdbc.queryForMap("""
            SELECT NVL(SUM(CASE WHEN STATUS='REFUNDED' THEN RETURN_AMOUNT ELSE 0 END),0) SELLER_CONFIRMED_RETURN_REFUNDS,
                   SUM(CASE WHEN STATUS='REFUNDED' THEN 1 ELSE 0 END) CONFIRMED_RETURN_COUNT
            FROM SELLER_RETURN_CASES WHERE REFUND_COMPLETED_AT>=? AND REFUND_COMPLETED_AT<?
            """, start, endExclusive);

        Map<String,Object> adjustmentRefunds = jdbc.queryForMap("""
            SELECT NVL(SUM(CASE WHEN STATUS='REFUND_REPORTED' THEN REFUND_AMOUNT ELSE 0 END),0) SELLER_REPORTED_ADJUSTMENT_REFUNDS,
                   SUM(CASE WHEN STATUS='REFUND_REPORTED' THEN 1 ELSE 0 END) REPORTED_ADJUSTMENT_REFUND_COUNT
            FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE REFUND_REPORTED_AT>=? AND REFUND_REPORTED_AT<?
            """, start, endExclusive);

        long unassessedTaxComponents = taxComponents.stream().mapToLong(row -> number(row.get("UNASSESSED_COMPONENTS"))).sum();
        long notApplicableTaxComponents = taxComponents.stream().mapToLong(row -> number(row.get("NOT_APPLICABLE_COMPONENTS"))).sum();
        Map<String,Object> adminRefunds = jdbc.queryForMap("""
            SELECT NVL(SUM(CASE WHEN STATUS='PROCESSED' THEN AMOUNT ELSE 0 END),0) PROCESSED_ADMIN_REFUNDS,
                   NVL(SUM(CASE WHEN STATUS='REQUESTED' THEN AMOUNT ELSE 0 END),0) PENDING_ADMIN_REFUNDS,
                   NVL(SUM(CASE WHEN STATUS='PROCESSED' THEN COMMISSION_REFUND_BASIS ELSE 0 END),0) ADMIN_COMMISSION_REFUND_BASIS,
                   SUM(CASE WHEN STATUS='PROCESSED' THEN 1 ELSE 0 END) PROCESSED_ADMIN_REFUND_COUNT,
                   SUM(CASE WHEN STATUS='REQUESTED' THEN 1 ELSE 0 END) PENDING_ADMIN_REFUND_COUNT,
                   SUM(CASE WHEN STATUS='PROCESSED' AND COMMISSION_REFUND_BASIS IS NULL THEN 1 ELSE 0 END) PROCESSED_ADMIN_REFUNDS_WITH_UNKNOWN_BASIS
            FROM ADMIN_ORDER_REFUNDS
            WHERE (STATUS='PROCESSED' AND PROCESSED_AT>=? AND PROCESSED_AT<?)
               OR (STATUS='REQUESTED' AND REQUESTED_AT>=? AND REQUESTED_AT<?)
            """, start, endExclusive, start, endExclusive);

        BigDecimal commission = money(ledger.get("COMMISSION_NET"));
        BigDecimal platform = money(sellerFees.get("SELLER_PLATFORM_FEE_CHARGES"));
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("periodStart", from);
        result.put("periodEnd", to);
        result.put("currency", "INR");
        result.put("orderCount", orders.get("ORDER_COUNT"));
        result.put("snapshotOrderCount", orders.get("SNAPSHOT_ORDER_COUNT"));
        result.put("legacyOrdersWithoutSnapshot", orders.get("LEGACY_ORDERS_WITHOUT_SNAPSHOT"));
        result.put("productGmv", money(orders.get("PRODUCT_GMV")));
        result.put("discounts", money(orders.get("DISCOUNTS")));
        result.put("commissionAccrued", money(ledger.get("COMMISSION_ACCRUED")));
        result.put("commissionReversed", money(ledger.get("COMMISSION_REVERSED")));
        result.put("commissionRevenueNet", commission);
        result.put("sellerPlatformFeeCharges", platform);
        result.put("kuRevenueRecognizedFromSellerCharges", commission.add(platform));
        result.put("buyerDeliveryFees", money(orders.get("BUYER_DELIVERY_FEES")));
        result.put("buyerPlatformFees", money(orders.get("BUYER_PLATFORM_FEES")));
        // Liability movements are distinct from buyer order totals and statutory revenue.
        result.put("buyerFeeRemittanceAccrued", money(sellerFees.get("BUYER_FEE_ACCRUED")));
        result.put("buyerFeeRemittanceReversed", money(sellerFees.get("BUYER_FEE_REVERSED")));
        result.put("buyerPlatformFeeRecognition", "UNRESOLVED_PENDING_SUPPLIER_AND_TAX_CLASSIFICATION");
        result.put("deliveryRevenueRecognition", "UNRESOLVED_PENDING_SIGNED_DELIVERY_MODEL");
        result.put("taxAssessment", number(orders.get("ORDER_COUNT")) == 0 ? "NO_ORDER_DATA"
                : number(orders.get("TAX_UNASSESSED_ORDERS")) > 0 || unassessedTaxComponents > 0
                ? "NOT_ASSESSED_FOR_ONE_OR_MORE_ORDERS_OR_COMPONENTS" : "NO_UNASSESSED_COMPONENTS_NOT_A_LEGAL_TAX_CONCLUSION");
        result.put("unassessedTaxComponentCount", unassessedTaxComponents);
        result.put("notApplicableTaxComponentCount", notApplicableTaxComponents);
        result.put("taxComponents", taxComponents);
        result.put("invoicesIssued", money(invoices.get("INVOICED_GROSS")));
        result.put("invoicePaidAmount", money(invoices.get("INVOICE_PAID")));
        result.put("creditNotesIssued", money(creditNotes.get("CREDIT_NOTES_ISSUED")));
        result.put("creditNoteCount", creditNotes.get("CREDIT_NOTE_COUNT"));
        result.put("invoiceOutstandingAfterCredits", money(invoices.get("OUTSTANDING")));
        result.put("invoiceCount", invoices.get("INVOICE_COUNT"));
        result.put("verifiedPrepaidReceipts", money(prepaid.get("VERIFIED_PREPAID_RECEIPTS")));
        result.put("prepaidAllocated", money(prepaid.get("PREPAID_ALLOCATED")));
        result.put("prepaidRestored", money(prepaid.get("PREPAID_RESTORED")));
        result.put("sellerConfirmedReturnRefunds", money(refunds.get("SELLER_CONFIRMED_RETURN_REFUNDS")));
        result.put("sellerReportedAdjustmentRefunds", money(adjustmentRefunds.get("SELLER_REPORTED_ADJUSTMENT_REFUNDS")));
        result.put("processedAdminRefunds", money(adminRefunds.get("PROCESSED_ADMIN_REFUNDS")));
        result.put("processedAdminRefunds", money(adminRefunds.get("PROCESSED_ADMIN_REFUNDS")));
        result.put("pendingAdminRefunds", money(adminRefunds.get("PENDING_ADMIN_REFUNDS")));
        result.put("adminCommissionRefundBasis", money(adminRefunds.get("ADMIN_COMMISSION_REFUND_BASIS")));
        result.put("processedAdminRefundCount", adminRefunds.get("PROCESSED_ADMIN_REFUND_COUNT"));
        result.put("pendingAdminRefundCount", adminRefunds.get("PENDING_ADMIN_REFUND_COUNT"));
        result.put("processedAdminRefundsWithUnknownBasis", adminRefunds.get("PROCESSED_ADMIN_REFUNDS_WITH_UNKNOWN_BASIS"));
        result.put("adminRefundProviderReferencesAreIndependentlyVerified", false);
        result.put("sellerReportedRefundsAreIndependentlyVerified", false);
        result.put("sellerConfirmedReturnRefundsAreIndependentlyVerified", false);
        result.put("deliveryUnresolvedOrders", orders.get("DELIVERY_UNRESOLVED_ORDERS"));
        result.put("notes", List.of(
            "Product GMV is snapshot-backed product value and is not KuraliUpdates revenue.",
            "Legacy orders without a financial snapshot are counted separately and excluded from snapshot-backed GMV.",
            "Product GST is seller tax and excluded from KuraliUpdates revenue.",
            "KU revenue shown here includes net commission ledger and seller platform charges only.",
            "Buyer platform fee and delivery amounts are shown separately and are not recognized as KU revenue while supplier classification is unresolved.",
            "Verified prepaid receipts are seller-to-KU payments; buyer-to-seller direct payments are excluded.",
            "Tax amounts are shown only for components explicitly marked CONFIGURED; unassessed amounts are not treated as zero-rated or exempt.",
            "NOT_APPLICABLE source component status is counted separately and is not a legal exemption or zero-rating conclusion.",
            "Seller-confirmed return refunds and seller-reported adjustment refunds are external seller reports, not independently verified by KuraliUpdates.",
            "Historical admin refunds with a NULL product commission basis are unknown, not zero; reconcile their source evidence before further product refunds on the same order.",
            "Admin refund provider references are recorded by an administrator but are not independently verified by KuraliUpdates; these are external refund records, not evidence of KU cash outflow.",
            "Historical admin refunds have an unknown product commission basis until explicitly recorded; NULL is not interpreted as zero.",
            "Seller platform-fee charges are shown as recorded; no automatic post-accrual fee reversal is inferred without an approved fee-refund policy."
        ));
        return result;
    }

    private void validate(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from) || to.isAfter(from.plusMonths(12)))
            throw new IllegalArgumentException("Select a valid report period of up to twelve months");
    }
    private BigDecimal money(Object value) {
        if (value == null) return BigDecimal.ZERO;
        if (value instanceof BigDecimal b) return b;
        if (value instanceof Number n) return new BigDecimal(n.toString());
        return new BigDecimal(String.valueOf(value));
    }
    private long number(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }
}
