package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SellerPurchaseInvoiceReviewService {
    private final JdbcTemplate jdbc;

    private void lockEditableInvoice(String invoiceId, String sellerId) {
        java.util.List<String> statuses = jdbc.queryForList(
                "SELECT INVOICE_STATUS FROM SELLER_PURCHASE_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=? FOR UPDATE",
                String.class, invoiceId, sellerId);
        if (statuses.isEmpty() || !"NEEDS_REVIEW".equalsIgnoreCase(statuses.get(0))) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Purchase bill draft not found");
        }
    }

    @Transactional
    public Map<String, Object> addManualItem(String invoiceId, String sellerId, String name,
                                             BigDecimal quantity, String unit, BigDecimal purchaseCost) {
        if (name == null || name.isBlank() || name.trim().length() > 255
                || quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0
                || quantity.stripTrailingZeros().scale() > 0
                || quantity.compareTo(new BigDecimal("1000000")) > 0
                || purchaseCost != null && purchaseCost.compareTo(BigDecimal.ZERO) < 0
                || purchaseCost != null && purchaseCost.compareTo(new BigDecimal("10000000")) > 0
                || unit != null && (unit.isBlank() || unit.trim().length() > 50)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Enter a product name, valid quantity, unit and non-negative purchase cost");
        }
        lockEditableInvoice(invoiceId, sellerId);
        String id = "invi-" + UUID.randomUUID();
        Integer line = jdbc.queryForObject(
                "SELECT NVL(MAX(LINE_NUMBER),0)+1 FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=?",
                Integer.class, invoiceId);
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("INSERT INTO SELLER_PURCHASE_INVOICE_ITEMS (ITEM_ID,INVOICE_ID,LINE_NUMBER,EXTRACTED_NAME,EXTRACTED_QUANTITY,UNIT,PURCHASE_UNIT_COST,CONFIDENCE,REVIEW_STATUS,CREATED_AT,UPDATED_AT) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                id, invoiceId, line, name.trim(), quantity, unit == null ? "piece" : unit,
                purchaseCost, new BigDecimal("100"), "PENDING", now, now);
        return Map.of("itemId", id, "status", "PENDING_REVIEW");
    }

    @Transactional
    public Map<String, Object> reviewItem(String invoiceId, String sellerId, String itemId,
                                         BigDecimal quantity, BigDecimal mrp, BigDecimal sellerPrice) {
        if (mrp == null || mrp.compareTo(BigDecimal.ZERO) <= 0 || sellerPrice == null
                || sellerPrice.compareTo(BigDecimal.ZERO) <= 0 || quantity == null
                || quantity.compareTo(BigDecimal.ZERO) <= 0
                || quantity.stripTrailingZeros().scale() > 0
                || quantity.compareTo(new BigDecimal("1000000")) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid quantity and selling price");
        }
        lockEditableInvoice(invoiceId, sellerId);
        Map<String, Object> item = jdbc.queryForMap(
                "SELECT i.ITEM_ID,i.EXTRACTED_NAME,i.PURCHASE_UNIT_COST,i.MRP FROM SELLER_PURCHASE_INVOICE_ITEMS i JOIN SELLER_PURCHASE_INVOICES h ON h.INVOICE_ID=i.INVOICE_ID WHERE i.ITEM_ID=? AND i.INVOICE_ID=? AND h.SELLER_ID=? AND i.REVIEW_STATUS='PENDING'",
                itemId, invoiceId, sellerId);
        BigDecimal effectiveMrp = mrp != null ? mrp : (BigDecimal) item.get("MRP");
        BigDecimal cost = (BigDecimal) item.get("PURCHASE_UNIT_COST");
        if (effectiveMrp != null && sellerPrice.compareTo(effectiveMrp) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Selling price cannot exceed MRP");
        }
        BigDecimal discount = effectiveMrp == null ? BigDecimal.ZERO
                : effectiveMrp.subtract(sellerPrice).multiply(new BigDecimal("100"))
                .divide(effectiveMrp, 2, RoundingMode.HALF_UP);
        int changed = jdbc.update("UPDATE SELLER_PURCHASE_INVOICE_ITEMS SET EXTRACTED_QUANTITY=?,MRP=?,SELLER_PRICE=?,DISCOUNT_PERCENT=?,REVIEW_STATUS='CONFIRMED',UPDATED_AT=? WHERE ITEM_ID=? AND INVOICE_ID=? AND REVIEW_STATUS='PENDING'",
                quantity, effectiveMrp, sellerPrice, discount, LocalDateTime.now(), itemId, invoiceId);
        if (changed != 1) throw new ApiException(HttpStatus.CONFLICT, "This invoice line changed; refresh the bill before retrying");
        return Map.of("itemId", itemId, "purchaseCost", cost == null ? BigDecimal.ZERO : cost,
                "sellerPrice", sellerPrice, "discountPercent", discount,
                "estimatedGrossMargin", cost == null ? BigDecimal.ZERO : sellerPrice.subtract(cost));
    }

    @Transactional
    public Map<String, Object> skipItem(String invoiceId, String sellerId, String itemId) {
        lockEditableInvoice(invoiceId, sellerId);
        int changed = jdbc.update("UPDATE SELLER_PURCHASE_INVOICE_ITEMS SET REVIEW_STATUS='SKIPPED',UPDATED_AT=? WHERE ITEM_ID=? AND INVOICE_ID=? AND REVIEW_STATUS='PENDING' AND EXISTS (SELECT 1 FROM SELLER_PURCHASE_INVOICES h WHERE h.INVOICE_ID=? AND h.SELLER_ID=?)",
                LocalDateTime.now(), itemId, invoiceId, invoiceId, sellerId);
        if (changed == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Pending invoice line not found");
        return Map.of("itemId", itemId, "status", "SKIPPED");
    }

    @Transactional
    public Map<String, Object> completeReview(String invoiceId, String sellerId) {
        lockEditableInvoice(invoiceId, sellerId);
        Integer pending = jdbc.queryForObject(
                "SELECT COUNT(*) FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=? AND REVIEW_STATUS='PENDING'",
                Integer.class, invoiceId);
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=? AND REVIEW_STATUS='CONFIRMED'",
                Integer.class, invoiceId);
        if (pending != null && pending > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Review or skip every extracted line before finishing");
        }
        if (count == null || count == 0) throw new ApiException(HttpStatus.BAD_REQUEST, "Confirm at least one product");
        int changed = jdbc.update("UPDATE SELLER_PURCHASE_INVOICES SET INVOICE_STATUS='CONFIRMED',UPDATED_AT=? WHERE INVOICE_ID=? AND SELLER_ID=? AND INVOICE_STATUS='NEEDS_REVIEW'",
                LocalDateTime.now(), invoiceId, sellerId);
        if (changed != 1) throw new ApiException(HttpStatus.CONFLICT, "The purchase bill changed; refresh before finishing review");
        return Map.of("invoiceId", invoiceId, "status", "CONFIRMED", "confirmedItems", count,
                "message", "Bill review completed. Inventory publication is not automatic; confirmed rows remain available for stock posting.");
    }
}
