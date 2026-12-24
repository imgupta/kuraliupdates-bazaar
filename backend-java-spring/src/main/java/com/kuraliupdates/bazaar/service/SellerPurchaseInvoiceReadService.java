package com.kuraliupdates.bazaar.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SellerPurchaseInvoiceReadService {
    private final JdbcTemplate jdbc;
    private final SellerInvoiceLineParser invoiceLineParser;

    @Transactional(readOnly = true)
    public Map<String, Object> invoice(String invoiceId, String sellerId) {
        Map<String, Object> header = jdbc.queryForMap(
                "SELECT INVOICE_ID,FILE_NAME,CONTENT_TYPE,FILE_SIZE,OCR_STATUS,INVOICE_STATUS,CREATED_AT FROM SELLER_PURCHASE_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=?",
                invoiceId, sellerId);
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT ITEM_ID,LINE_NUMBER,EXTRACTED_NAME,EXTRACTED_QUANTITY,UNIT,PURCHASE_UNIT_COST,MRP,SELLER_PRICE,DISCOUNT_PERCENT,CONFIDENCE,REVIEW_STATUS FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=? ORDER BY LINE_NUMBER",
                invoiceId);
        header.put("items", items);
        String extractedText = jdbc.queryForObject(
                "SELECT OCR_TEXT FROM SELLER_PURCHASE_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=?",
                String.class, invoiceId, sellerId);
        SellerInvoiceLineParser.ParseResult parsed = invoiceLineParser.parse(extractedText);
        header.put("documentType", parsed.documentType());
        if ("SALES_RECEIPT".equals(parsed.documentType())) {
            header.put("reviewMessage", "This appears to be a point-of-sale receipt, not a supplier purchase bill.");
        }
        return header;
    }
}
