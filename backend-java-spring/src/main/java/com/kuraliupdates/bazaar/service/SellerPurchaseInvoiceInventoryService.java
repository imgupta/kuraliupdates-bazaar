package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.product.ProductResponse;
import com.kuraliupdates.bazaar.dto.seller.SellerProductRequest;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SellerPurchaseInvoiceInventoryService {
    private final JdbcTemplate jdbc;
    private final SellerService sellerService;

    @Transactional
    public Map<String, Object> postToInventory(String authorization, SellerEntity seller, String invoiceId) {
        List<String> sellerStatuses = jdbc.queryForList(
                "SELECT STATUS FROM SELLERS WHERE SELLER_ID=? FOR UPDATE",
                String.class, seller.getSellerId());
        if (sellerStatuses.isEmpty() || !"APPROVED".equalsIgnoreCase(sellerStatuses.get(0))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Your shop must be approved before adding inventory");
        }
        List<String> invoiceStatuses = jdbc.queryForList(
                "SELECT INVOICE_STATUS FROM SELLER_PURCHASE_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=? FOR UPDATE",
                String.class, invoiceId, seller.getSellerId());
        if (invoiceStatuses.isEmpty() || !("NEEDS_REVIEW".equalsIgnoreCase(invoiceStatuses.get(0))
                || "CONFIRMED".equalsIgnoreCase(invoiceStatuses.get(0)))) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "This purchase bill is no longer awaiting review. Refresh your bills and try again.");
        }
        Integer pendingLines = jdbc.queryForObject(
                "SELECT COUNT(*) FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=? AND REVIEW_STATUS='PENDING'",
                Integer.class, invoiceId);
        if (pendingLines != null && pendingLines > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Review or skip every invoice line before adding confirmed products to inventory");
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT ITEM_ID,EXTRACTED_NAME,EXTRACTED_QUANTITY,UNIT,MRP,SELLER_PRICE FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=? AND REVIEW_STATUS='CONFIRMED' AND CREATED_PRODUCT_ID IS NULL AND EXISTS (SELECT 1 FROM SELLER_PURCHASE_INVOICES h WHERE h.INVOICE_ID=SELLER_PURCHASE_INVOICE_ITEMS.INVOICE_ID AND h.SELLER_ID=?) ORDER BY LINE_NUMBER",
                invoiceId, seller.getSellerId());
        if (rows.isEmpty()) throw new ApiException(HttpStatus.CONFLICT, "No reviewed products are ready to add");
        if (authorization == null || !authorization.startsWith("Bearer ") || authorization.substring(7).isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Your seller session has expired. Please sign in again.");
        }
        String token = authorization.substring(7).trim();
        String productCategory = Optional.ofNullable(seller.getCategory()).map(String::trim)
                .filter(value -> !value.isEmpty()).orElse("Grocery");
        int added = 0;
        for (Map<String, Object> row : rows) {
            BigDecimal mrp = (BigDecimal) row.get("MRP");
            BigDecimal price = (BigDecimal) row.get("SELLER_PRICE");
            BigDecimal quantity = (BigDecimal) row.get("EXTRACTED_QUANTITY");
            String productName = Objects.toString(row.get("EXTRACTED_NAME"), "").trim();
            if (productName.isEmpty()) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "A confirmed invoice line has no product name. Edit the line before posting.");
            }
            if (mrp == null || price == null || quantity == null) {
                throw new ApiException(HttpStatus.CONFLICT, "Every product needs a quantity, MRP and selling price");
            }
            int stock;
            try {
                stock = quantity.intValueExact();
            } catch (ArithmeticException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Stock must be a whole number; correct the unit quantity before posting");
            }
            if (stock <= 0) throw new ApiException(HttpStatus.BAD_REQUEST, "Stock quantity must be greater than zero");
            SellerProductRequest request = new SellerProductRequest(productName, productCategory,
                    "Added from reviewed purchase bill", null, mrp, price, BigDecimal.ZERO, stock,
                    Objects.toString(row.get("UNIT"), "piece"), List.of("purchase-invoice"), false);
            ProductResponse product = sellerService.addProduct(token, request);
            int linked = jdbc.update(
                    "UPDATE SELLER_PURCHASE_INVOICE_ITEMS SET CREATED_PRODUCT_ID=?,UPDATED_AT=? WHERE ITEM_ID=? AND INVOICE_ID=? AND REVIEW_STATUS='CONFIRMED' AND CREATED_PRODUCT_ID IS NULL",
                    product.productId(), LocalDateTime.now(), row.get("ITEM_ID"), invoiceId);
            if (linked != 1) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "A product line changed while inventory was being posted. Refresh and try again.");
            }
            added++;
        }
        int completed = jdbc.update(
                "UPDATE SELLER_PURCHASE_INVOICES SET INVOICE_STATUS='CONFIRMED',UPDATED_AT=? WHERE INVOICE_ID=? AND SELLER_ID=? AND INVOICE_STATUS IN ('NEEDS_REVIEW','CONFIRMED')",
                LocalDateTime.now(), invoiceId, seller.getSellerId());
        if (completed != 1) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "The purchase bill changed while inventory was being posted. Refresh and try again.");
        }
        return Map.of("invoiceId", invoiceId, "productsAdded", added, "status", "POSTED");
    }
}
