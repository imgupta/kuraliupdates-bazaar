package com.kuraliupdates.bazaar.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SellerPurchaseInvoiceDirectoryService {
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listNeedsReview(String sellerId) {
        return jdbc.queryForList(
                "SELECT INVOICE_ID,FILE_NAME,OCR_STATUS,INVOICE_STATUS,CREATED_AT FROM SELLER_PURCHASE_INVOICES WHERE SELLER_ID=? AND INVOICE_STATUS='NEEDS_REVIEW' ORDER BY CREATED_AT DESC FETCH FIRST 1 ROW ONLY",
                sellerId);
    }
}
