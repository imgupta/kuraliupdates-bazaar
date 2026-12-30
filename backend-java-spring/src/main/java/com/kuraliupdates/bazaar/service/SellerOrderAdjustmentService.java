package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SellerOrderAdjustmentService {
    private final JdbcTemplate jdbc;
    private final SellerService sellerService;
    private final RefundDestinationCrypto destinationCrypto;
    private final SellerCommercialLedgerService sellerCommercialLedgerService;

    @Transactional
    public Map<String,Object> create(String token, String orderId, List<?> requestedItems,
                                     String reason, String idempotencyKey) {
        SellerEntity seller = sellerService.getCurrentSeller(token);
        requireApproved(seller);
        String key = clean(idempotencyKey, 100);
        if (key.isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "An idempotency key is required");
        if (requestedItems == null || requestedItems.isEmpty() || requestedItems.size() > 50)
            throw new ApiException(HttpStatus.BAD_REQUEST, "Select at least one unavailable product");
        String note = clean(reason, 500);
        if (note.isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "A reason is required for unavailable items");

        jdbc.queryForList("SELECT SELLER_ID FROM SELLERS WHERE SELLER_ID=? FOR UPDATE", seller.getSellerId());
        List<Map<String,Object>> replay = jdbc.queryForList(
                "SELECT BATCH_ID,ORDER_ID FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE SELLER_ID=? AND IDEMPOTENCY_KEY=?",
                seller.getSellerId(), key);
        if (!replay.isEmpty()) {
            if (!orderId.equals(String.valueOf(replay.get(0).get("ORDER_ID"))))
                throw new ApiException(HttpStatus.CONFLICT, "This idempotency key was already used for another order");
            return sellerCase(String.valueOf(replay.get(0).get("BATCH_ID")), seller.getSellerId(), true);
        }

        Map<String,Object> order = one("SELECT ORDER_ID,SELLER_ID,BUYER_USER_ID,BUYER_EMAIL,BUYER_PHONE,STATUS,PAYMENT_METHOD,PAYMENT_STATUS,FULFILMENT_STATUS,SUBTOTAL,NVL(BILL_DISCOUNT_AMOUNT,0) AS BILL_DISCOUNT_AMOUNT,NVL(COUPON_DISCOUNT_AMOUNT,0) AS COUPON_DISCOUNT_AMOUNT,NVL(DELIVERY_FEE,0) AS DELIVERY_FEE,TOTAL_AMOUNT FROM ORDERS WHERE ORDER_ID=? FOR UPDATE", orderId);
        if (!seller.getSellerId().equals(str(order,"SELLER_ID")))
            throw new ApiException(HttpStatus.NOT_FOUND, "Order not found");
        if (str(order,"BUYER_USER_ID").isBlank())
            throw new ApiException(HttpStatus.CONFLICT, "This legacy order has no verified buyer account link. Contact support before changing its payable amount.");
        if (!"ACCEPTED_BY_SELLER".equalsIgnoreCase(str(order,"STATUS")))
            throw new ApiException(HttpStatus.CONFLICT, "Unavailable items can only be reported after accepting the order and before dispatch");
        List<Map<String,Object>> replayAfterLock = jdbc.queryForList(
                "SELECT BATCH_ID,ORDER_ID FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE SELLER_ID=? AND IDEMPOTENCY_KEY=?",
                seller.getSellerId(), key);
        if (!replayAfterLock.isEmpty()) {
            if (!orderId.equals(String.valueOf(replayAfterLock.get(0).get("ORDER_ID"))))
                throw new ApiException(HttpStatus.CONFLICT, "This idempotency key was already used for another order");
            return sellerCase(String.valueOf(replayAfterLock.get(0).get("BATCH_ID")), seller.getSellerId(), true);
        }
        boolean orderPaid = "PAID".equalsIgnoreCase(str(order,"PAYMENT_STATUS"));
        if ("UPI".equalsIgnoreCase(str(order,"PAYMENT_METHOD"))) {
            List<Map<String,Object>> paymentRows = jdbc.queryForList("SELECT PAYMENT_STATUS,REFUND_STATUS FROM ORDER_SELLER_PAYMENTS WHERE ORDER_ID=?", orderId);
            if (!paymentRows.isEmpty()) {
                String paymentState = String.valueOf(paymentRows.get(0).get("PAYMENT_STATUS"));
                if ("AWAITING_SELLER_CONFIRMATION".equalsIgnoreCase(paymentState))
                    throw new ApiException(HttpStatus.CONFLICT, "The buyer has submitted a UPI reference. Verify the payment first, then record unavailable items.");
                if ("CANCELLED".equalsIgnoreCase(paymentState) && !orderPaid)
                    throw new ApiException(HttpStatus.CONFLICT, "The UPI payment attempt is cancelled. Contact support before changing this order.");
                if ("PAYMENT_CONFIRMED".equalsIgnoreCase(paymentState) != orderPaid)
                    throw new ApiException(HttpStatus.CONFLICT, "Order and seller payment states do not match. Refresh payment status or contact support.");
            }
        }
        Integer adminRefunds = jdbc.queryForObject("SELECT COUNT(*) FROM ADMIN_ORDER_REFUNDS WHERE ORDER_ID=? AND STATUS IN ('REQUESTED','PROCESSED')", Integer.class, orderId);
        Integer legacySellerRefunds = jdbc.queryForObject("SELECT COUNT(*) FROM ORDER_SELLER_PAYMENTS WHERE ORDER_ID=? AND REFUND_STATUS IN ('REQUESTED','INITIATED_BY_SELLER','COMPLETED_BY_SELLER')", Integer.class, orderId);
        if ((adminRefunds != null && adminRefunds > 0) || (legacySellerRefunds != null && legacySellerRefunds > 0))
            throw new ApiException(HttpStatus.CONFLICT, "A separate refund is already recorded for this order. Contact support before adjusting more items.");
        Integer open = jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE ORDER_ID=? AND STATUS IN ('REFUND_DETAILS_REQUIRED','REFUND_READY','REFUND_PENDING')", Integer.class, orderId);
        if (open != null && open > 0)
            throw new ApiException(HttpStatus.CONFLICT, "An item adjustment or refund is already awaiting completion for this order");

        var selections = new TreeMap<String,Integer>();
        for (Object entry : requestedItems) {
            if (!(entry instanceof Map<?,?> row))
                throw new ApiException(HttpStatus.BAD_REQUEST, "Each unavailable item selection must be an object");
            Object itemIdValue = row.get("itemId");
            String itemId = clean(itemIdValue == null ? "" : String.valueOf(itemIdValue), 64);
            int quantity = integer(row.get("unavailableQuantity"));
            if (itemId.isBlank() || quantity < 1 || selections.putIfAbsent(itemId, quantity) != null)
                throw new ApiException(HttpStatus.BAD_REQUEST, "Each selected product must have a unique item and positive unavailable quantity");
        }

        BigDecimal subtotal = decimal(order.get("SUBTOTAL"));
        BigDecimal discount = decimal(order.get("BILL_DISCOUNT_AMOUNT")).add(decimal(order.get("COUPON_DISCOUNT_AMOUNT")));
        BigDecimal netFactor = subtotal.signum() <= 0 ? BigDecimal.ZERO
                : subtotal.subtract(discount).max(BigDecimal.ZERO).divide(subtotal, 12, RoundingMode.HALF_UP);
        BigDecimal itemValueRemoved = BigDecimal.ZERO;
        Map<String,Map<String,Object>> itemSnapshots = new LinkedHashMap<>();
        Map<String,Integer> cumulativeUnavailable = new HashMap<>();
        for (Map.Entry<String,Integer> selection : selections.entrySet()) {
            Map<String,Object> item = one("SELECT ITEM_ID,QUANTITY,TOTAL_PRICE FROM ORDER_ITEMS WHERE ORDER_ID=? AND ITEM_ID=? FOR UPDATE", orderId, selection.getKey());
            int ordered = integer(item.get("QUANTITY"));
            int already = Optional.ofNullable(jdbc.queryForObject(
                    "SELECT NVL(SUM(UNAVAILABLE_QUANTITY),0) FROM SELLER_ORDER_ADJUSTMENT_ITEMS WHERE ITEM_ID=?",
                    Integer.class, selection.getKey())).orElse(0);
            if (selection.getValue() > ordered - already)
                throw new ApiException(HttpStatus.CONFLICT, "Unavailable quantity exceeds the remaining quantity for item " + selection.getKey());
            BigDecimal line = decimal(item.get("TOTAL_PRICE"));
            BigDecimal removed = line.multiply(BigDecimal.valueOf(selection.getValue()))
                    .divide(BigDecimal.valueOf(ordered), 8, RoundingMode.DOWN)
                    .multiply(netFactor).setScale(2, RoundingMode.DOWN);
            itemValueRemoved = itemValueRemoved.add(removed);
            cumulativeUnavailable.put(selection.getKey(), already + selection.getValue());
            itemSnapshots.put(selection.getKey(), Map.of("quantity", selection.getValue(), "value", removed));
        }

        List<Map<String,Object>> allItems = jdbc.queryForList("SELECT ITEM_ID,QUANTITY FROM ORDER_ITEMS WHERE ORDER_ID=? ORDER BY ITEM_ID", orderId);
        boolean allUnavailable = !allItems.isEmpty();
        for (Map<String,Object> item : allItems) {
            String itemId = str(item,"ITEM_ID");
            int total = integer(item.get("QUANTITY"));
            int prior = Optional.ofNullable(jdbc.queryForObject(
                    "SELECT NVL(SUM(UNAVAILABLE_QUANTITY),0) FROM SELLER_ORDER_ADJUSTMENT_ITEMS WHERE ITEM_ID=?",
                    Integer.class, itemId)).orElse(0);
            int current = cumulativeUnavailable.getOrDefault(itemId, prior);
            if (current < total) { allUnavailable = false; break; }
        }

        BigDecimal originalTotal = Optional.ofNullable(jdbc.queryForObject(
                "SELECT MIN(ORIGINAL_TOTAL_AMOUNT) FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE ORDER_ID=?",
                BigDecimal.class, orderId)).orElse(decimal(order.get("TOTAL_AMOUNT")));
        BigDecimal previouslyRemoved = Optional.ofNullable(jdbc.queryForObject(
                "SELECT NVL(SUM(ITEM_VALUE_REMOVED + DELIVERY_FEE_REFUND + BUYER_PLATFORM_FEE_REFUND),0) FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE ORDER_ID=?",
                BigDecimal.class, orderId)).orElse(BigDecimal.ZERO);
        BigDecimal remainingOrderValue = originalTotal.subtract(previouslyRemoved).max(BigDecimal.ZERO);
        BigDecimal deliveryRefund = BigDecimal.ZERO;
        BigDecimal buyerFeeRefund = BigDecimal.ZERO;
        if (allUnavailable) {
            // The original order snapshot is immutable. Never use today's fee rule for a refund.
            deliveryRefund = decimal(order.get("DELIVERY_FEE"));
            buyerFeeRefund = originalBuyerFee(orderId, originalTotal, subtotal.subtract(discount), deliveryRefund);
            BigDecimal remainingProducts = remainingOrderValue.subtract(deliveryRefund).subtract(buyerFeeRefund);
            if (remainingProducts.signum() < 0 || remainingProducts.compareTo(itemValueRemoved) < 0)
                throw new ApiException(HttpStatus.CONFLICT, "Order components exceed the remaining refundable amount");
            // Assign cents left by earlier prorating to products, never to delivery or the buyer fee.
            BigDecimal rounding = remainingProducts.subtract(itemValueRemoved);
            if (rounding.signum() > 0) {
                String last = selections.lastKey();
                var line = itemSnapshots.get(last);
                itemSnapshots.put(last, Map.of("quantity", line.get("quantity"),
                        "value", decimal(line.get("value")).add(rounding)));
            }
            itemValueRemoved = remainingProducts;
        }
        BigDecimal removedValue = itemValueRemoved.add(deliveryRefund).add(buyerFeeRefund);
        BigDecimal adjustedTotal = remainingOrderValue.subtract(removedValue).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        if (adjustedTotal.signum() == 0 && !allUnavailable)
            throw new ApiException(HttpStatus.CONFLICT, "This adjustment would leave a zero-value order with products still pending. Contact support to review the order.");
        boolean paid = orderPaid;
        BigDecimal refundAmount = paid ? removedValue : BigDecimal.ZERO;
        boolean refundRequired = paid && refundAmount.signum() > 0;
        String status = refundRequired ? "REFUND_DETAILS_REQUIRED" : "NO_REFUND_REQUIRED";
        String batchId = "OADJ-" + UUID.randomUUID().toString().replace("-","").substring(0,20).toUpperCase(Locale.ROOT);
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("INSERT INTO SELLER_ORDER_ADJUSTMENT_BATCHES (BATCH_ID,ORDER_ID,SELLER_ID,BUYER_USER_ID,STATUS,PAYMENT_METHOD,PAYMENT_STATUS_SNAPSHOT,ORIGINAL_TOTAL_AMOUNT,ITEM_VALUE_REMOVED,DELIVERY_FEE_REFUND,BUYER_PLATFORM_FEE_REFUND,REFUND_AMOUNT,ADJUSTED_TOTAL_AMOUNT,REASON,IDEMPOTENCY_KEY,CREATED_BY,CREATED_AT,UPDATED_AT) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                batchId, orderId, seller.getSellerId(), str(order,"BUYER_USER_ID"), status, str(order,"PAYMENT_METHOD"),
                str(order,"PAYMENT_STATUS"), originalTotal, itemValueRemoved, deliveryRefund, buyerFeeRefund, refundAmount, adjustedTotal, note, key,
                seller.getUserId(), now, now);
        for (Map.Entry<String,Map<String,Object>> selection : itemSnapshots.entrySet()) {
            jdbc.update("INSERT INTO SELLER_ORDER_ADJUSTMENT_ITEMS (ADJUSTMENT_ITEM_ID,BATCH_ID,ORDER_ID,ITEM_ID,UNAVAILABLE_QUANTITY,ITEM_VALUE_REMOVED,CREATED_AT) VALUES (?,?,?,?,?,?,?)",
                    "OAI-" + UUID.randomUUID().toString().replace("-","").substring(0,20).toUpperCase(Locale.ROOT),
                    batchId, orderId, selection.getKey(), selection.getValue().get("quantity"), selection.getValue().get("value"), now);
        }
        jdbc.update("UPDATE ORDERS SET TOTAL_AMOUNT=?,STATUS=?,FULFILMENT_STATUS=?,UPDATED_AT=? WHERE ORDER_ID=?",
                adjustedTotal, allUnavailable ? "CANCELLED" : str(order,"STATUS"),
                allUnavailable ? "CANCELLED" : str(order,"FULFILMENT_STATUS"), now, orderId);
        if (!paid && "UPI".equalsIgnoreCase(str(order,"PAYMENT_METHOD"))) {
            if (allUnavailable || adjustedTotal.signum() <= 0) {
                jdbc.update("UPDATE ORDER_SELLER_PAYMENTS SET PAYMENT_STATUS='CANCELLED',UPDATED_AT=? WHERE ORDER_ID=? AND PAYMENT_STATUS IN ('AWAITING_PAYMENT','AWAITING_SELLER_CONFIRMATION','PAYMENT_REJECTED','PAYMENT_EXPIRED')",
                        now, orderId);
            } else {
                jdbc.update("UPDATE ORDER_SELLER_PAYMENTS SET EXPECTED_AMOUNT=?,UPDATED_AT=? WHERE ORDER_ID=? AND PAYMENT_STATUS IN ('AWAITING_PAYMENT','AWAITING_SELLER_CONFIRMATION','PAYMENT_REJECTED','PAYMENT_EXPIRED')",
                        adjustedTotal, now, orderId);
            }
        }
        event(batchId, seller.getUserId(), "SELLER", "ITEMS_MARKED_UNAVAILABLE", null, status,
                "Selected unavailable item quantities; buyer approval is not required");
        queueBuyerNotice(orderId, str(order,"BUYER_EMAIL"), str(order,"BUYER_PHONE"),
                "SELLER_ITEMS_UNAVAILABLE", "The seller updated unavailable items for order " + orderId + ". Open order tracking to review the updated amount and refund status.");
        return sellerCase(batchId, seller.getSellerId(), true);
    }

    @Transactional
    public Map<String,Object> submitDestination(String batchId, UserEntity buyer, Map<String,Object> request) {
        if (request == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Refund destination details are required");
        Map<String,Object> batch = one("SELECT * FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE BATCH_ID=? AND BUYER_USER_ID=? FOR UPDATE", batchId, buyer.getUserId());
        String status = str(batch,"STATUS");
        if (!Set.of("REFUND_DETAILS_REQUIRED","REFUND_READY").contains(status))
            throw new ApiException(HttpStatus.CONFLICT, "Refund destination can no longer be changed for this adjustment");
        String type = requestText(request, "type").toUpperCase(Locale.ROOT);
        Map<String,String> details = new LinkedHashMap<>();
        String masked;
        if ("UPI".equals(type)) {
            String upi = requestText(request, "upiId").toLowerCase(Locale.ROOT);
            if (upi.length() > 128 || !upi.matches("[a-z0-9._-]{2,256}@[a-z0-9.-]{2,64}"))
                throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid UPI ID");
            details.put("upiId", upi); masked = maskUpi(upi);
        } else if ("GPAY".equals(type)) {
            String rawPhone = requestText(request, "mobileNumber");
            String phone = rawPhone.replaceAll("[^0-9]","");
            if (rawPhone.length() > 20 || !phone.matches("[6-9][0-9]{9}"))
                throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid 10-digit GPay-linked mobile number");
            details.put("mobileNumber", phone); masked = "******" + phone.substring(6);
        } else if ("BANK".equals(type)) {
            String holder = requestText(request, "accountHolderName");
            String account = requestText(request, "accountNumber").replaceAll("\\s","");
            String ifsc = requestText(request, "ifsc").toUpperCase(Locale.ROOT);
            if (holder.isBlank() || holder.length() > 150 || account.length() > 34
                    || !account.matches("[0-9]{6,34}") || ifsc.length() != 11
                    || !ifsc.matches("[A-Z]{4}0[A-Z0-9]{6}"))
                throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid account holder name, account number and IFSC");
            details.put("accountHolderName", holder); details.put("accountNumber", account); details.put("ifsc", ifsc);
            masked = "A/C ending " + account.substring(account.length()-4) + " · " + ifsc;
        } else {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose UPI, GPay or bank account as the refund destination");
        }
        String encrypted = destinationCrypto.encrypt(details);
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("UPDATE SELLER_ORDER_ADJUSTMENT_BATCHES SET STATUS='REFUND_READY',DESTINATION_TYPE=?,DESTINATION_CIPHERTEXT=?,DESTINATION_MASKED=?,UPDATED_AT=? WHERE BATCH_ID=?",
                type, encrypted, masked, now, batchId);
        event(batchId, buyer.getUserId(), "BUYER", "REFUND_DESTINATION_SUBMITTED", status, "REFUND_READY", "Sensitive destination encrypted at rest; only masked details appear in buyer history");
        return buyerCase(batchId, buyer.getUserId());
    }

    @Transactional(readOnly = true)
    public List<Map<String,Object>> buyerCases(String orderId, UserEntity buyer) {
        List<Map<String,Object>> owned = jdbc.queryForList("SELECT ORDER_ID FROM ORDERS WHERE ORDER_ID=? AND BUYER_USER_ID=?", orderId, buyer.getUserId());
        if (owned.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Order not found");
        List<Map<String,Object>> result = jdbc.queryForList("SELECT BATCH_ID AS \"batchId\",ORDER_ID AS \"orderId\",STATUS AS \"status\",PAYMENT_METHOD AS \"paymentMethod\",ITEM_VALUE_REMOVED AS \"itemValueRemoved\",DELIVERY_FEE_REFUND AS \"deliveryFeeRefund\",BUYER_PLATFORM_FEE_REFUND AS \"buyerPlatformFeeRefund\",REFUND_AMOUNT AS \"refundAmount\",ADJUSTED_TOTAL_AMOUNT AS \"adjustedTotalAmount\",DESTINATION_MASKED AS \"destinationMasked\",REFUND_REFERENCE AS \"refundReference\",REASON AS \"reason\",CREATED_AT AS \"createdAt\",UPDATED_AT AS \"updatedAt\" FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE ORDER_ID=? AND BUYER_USER_ID=? ORDER BY CREATED_AT DESC", orderId, buyer.getUserId());
        for (Map<String,Object> row : result) row.put("items", jdbc.queryForList("SELECT A.ITEM_ID AS \"itemId\",OI.PRODUCT_ID AS \"productId\",P.TITLE AS \"title\",A.UNAVAILABLE_QUANTITY AS \"unavailableQuantity\",A.ITEM_VALUE_REMOVED AS \"itemValueRemoved\" FROM SELLER_ORDER_ADJUSTMENT_ITEMS A JOIN ORDER_ITEMS OI ON OI.ITEM_ID=A.ITEM_ID AND OI.ORDER_ID=A.ORDER_ID JOIN PRODUCTS P ON P.PRODUCT_ID=OI.PRODUCT_ID WHERE A.BATCH_ID=? ORDER BY A.ITEM_ID", row.get("batchId")));
        return result;
    }

    @Transactional(readOnly = true)
    public List<Map<String,Object>> sellerCases(String token) {
        SellerEntity seller = approvedSeller(token);
        List<Map<String,Object>> result = jdbc.queryForList("SELECT BATCH_ID AS \"batchId\",ORDER_ID AS \"orderId\",BUYER_USER_ID AS \"buyerUserId\",STATUS AS \"status\",PAYMENT_METHOD AS \"paymentMethod\",ITEM_VALUE_REMOVED AS \"itemValueRemoved\",DELIVERY_FEE_REFUND AS \"deliveryFeeRefund\",BUYER_PLATFORM_FEE_REFUND AS \"buyerPlatformFeeRefund\",REFUND_AMOUNT AS \"refundAmount\",ADJUSTED_TOTAL_AMOUNT AS \"adjustedTotalAmount\",DESTINATION_TYPE AS \"destinationType\",DESTINATION_CIPHERTEXT AS \"destinationCiphertext\",DESTINATION_MASKED AS \"destinationMasked\",REFUND_REFERENCE AS \"refundReference\",REASON AS \"reason\",CREATED_AT AS \"createdAt\",UPDATED_AT AS \"updatedAt\" FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE SELLER_ID=? ORDER BY CREATED_AT DESC", seller.getSellerId());
        for (Map<String,Object> row : result) {
            String ciphertext = str(row,"destinationCiphertext");
            row.remove("destinationCiphertext");
            if (!ciphertext.isBlank()) row.put("destinationVersion", destinationCrypto.version(ciphertext, row.get("updatedAt")));
            row.put("items", jdbc.queryForList("SELECT A.ITEM_ID AS \"itemId\",OI.PRODUCT_ID AS \"productId\",P.TITLE AS \"title\",A.UNAVAILABLE_QUANTITY AS \"unavailableQuantity\",A.ITEM_VALUE_REMOVED AS \"itemValueRemoved\" FROM SELLER_ORDER_ADJUSTMENT_ITEMS A JOIN ORDER_ITEMS OI ON OI.ITEM_ID=A.ITEM_ID AND OI.ORDER_ID=A.ORDER_ID JOIN PRODUCTS P ON P.PRODUCT_ID=OI.PRODUCT_ID WHERE A.BATCH_ID=? ORDER BY A.ITEM_ID", row.get("batchId")));
        }
        return result;
    }

    @Transactional
    public Map<String,Object> startRefund(String token, String batchId, String expectedDestinationVersion) {
        SellerEntity seller = approvedSeller(token);
        Map<String,Object> batch = one("SELECT * FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE BATCH_ID=? AND SELLER_ID=? FOR UPDATE", batchId, seller.getSellerId());
        String status = str(batch,"STATUS");
        if ("REFUND_PENDING".equals(status)) return sellerCase(batchId, seller.getSellerId(), true);
        if (!"REFUND_READY".equals(status)) throw new ApiException(HttpStatus.CONFLICT, "Refund is not ready to be executed");
        String ciphertext = str(batch,"DESTINATION_CIPHERTEXT");
        String currentVersion = destinationCrypto.version(ciphertext, batch.get("UPDATED_AT"));
        if (expectedDestinationVersion == null || expectedDestinationVersion.isBlank() || !currentVersion.equals(expectedDestinationVersion))
            throw new ApiException(HttpStatus.CONFLICT, "Buyer refund details changed. Reopen the destination and verify it before starting the transfer.");
        jdbc.update("UPDATE SELLER_ORDER_ADJUSTMENT_BATCHES SET STATUS='REFUND_PENDING',UPDATED_AT=? WHERE BATCH_ID=?", LocalDateTime.now(), batchId);
        event(batchId, seller.getUserId(), "SELLER", "EXTERNAL_REFUND_STARTED", status, "REFUND_PENDING", "Seller must execute the transfer outside KuraliUpdates");
        return sellerCase(batchId, seller.getSellerId(), true);
    }

    @Transactional
    public Map<String,Object> completeRefund(String token, String batchId, String reference) {
        SellerEntity seller = approvedSeller(token);
        String ref = clean(reference, 150);
        if (ref.length() < 6) throw new ApiException(HttpStatus.BAD_REQUEST, "Enter the actual UPI/bank transaction reference");
        Map<String,Object> batch = one("SELECT * FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE BATCH_ID=? AND SELLER_ID=? FOR UPDATE", batchId, seller.getSellerId());
        String status = str(batch,"STATUS");
        Integer duplicateReference = jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE UPPER(REFUND_REFERENCE)=UPPER(?) AND BATCH_ID<>?", Integer.class, ref, batchId);
        if (duplicateReference != null && duplicateReference > 0)
            throw new ApiException(HttpStatus.CONFLICT, "This transaction reference has already been recorded");
        if ("REFUND_REPORTED".equals(status) && ref.equals(str(batch,"REFUND_REFERENCE")))
            return sellerCase(batchId, seller.getSellerId(), true);
        if (!"REFUND_PENDING".equals(status)) throw new ApiException(HttpStatus.CONFLICT, "Only a pending external refund can be completed");
        int changed = jdbc.update("UPDATE SELLER_ORDER_ADJUSTMENT_BATCHES SET STATUS='REFUND_REPORTED',REFUND_REFERENCE=?,REFUND_REPORTED_AT=?,UPDATED_AT=? WHERE BATCH_ID=? AND STATUS='REFUND_PENDING'",
                ref, LocalDateTime.now(), LocalDateTime.now(), batchId);
        if (changed != 1) throw new ApiException(HttpStatus.CONFLICT, "Refund state changed. Refresh before retrying.");
        event(batchId, seller.getUserId(), "SELLER", "EXTERNAL_REFUND_REPORTED", status, "REFUND_REPORTED", "Seller-reported completion; not independently verified by KuraliUpdates");
        if (batch.get("BUYER_PLATFORM_FEE_REFUND") instanceof BigDecimal fee && fee.signum() > 0) {
            sellerCommercialLedgerService.reverseBuyerFee(str(batch,"ORDER_ID"), str(batch,"SELLER_ID"), fee);
        }
        // Reverse only the removed product value. Delivery-fee refund is a separate
        // pass-through/service-policy amount and is not part of seller commission basis.
        BigDecimal commissionRefundBasis = decimal(batch.get("ITEM_VALUE_REMOVED"));
        if (commissionRefundBasis.signum() > 0) {
            sellerCommercialLedgerService.reverseCommission(Map.of(
                "ORDER_ID", str(batch, "ORDER_ID"),
                "SELLER_ID", seller.getSellerId(),
                "RETURN_AMOUNT", commissionRefundBasis
            ), batchId);
        }
        Map<String,Object> buyerContact = one("SELECT BUYER_EMAIL,BUYER_PHONE FROM ORDERS WHERE ORDER_ID=?", str(batch,"ORDER_ID"));
        queueBuyerNotice(str(batch,"ORDER_ID"), str(buyerContact,"BUYER_EMAIL"), str(buyerContact,"BUYER_PHONE"), "SELLER_REFUND_REPORTED",
                "The seller has reported a refund for order " + str(batch,"ORDER_ID") + ". Reference: " + ref);
        return sellerCase(batchId, seller.getSellerId(), true);
    }

    @Transactional
    public Map<String,Object> refundFailed(String token, String batchId, boolean confirmsNoTransfer, String reason) {
        SellerEntity seller = approvedSeller(token);
        if (!confirmsNoTransfer) throw new ApiException(HttpStatus.BAD_REQUEST, "Confirm that the bank/UPI transfer did not complete before allowing another attempt");
        String note = clean(reason, 500);
        if (note.isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "A failure reason is required");
        Map<String,Object> batch = one("SELECT * FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE BATCH_ID=? AND SELLER_ID=? FOR UPDATE", batchId, seller.getSellerId());
        String status = str(batch,"STATUS");
        if (!"REFUND_PENDING".equals(status)) throw new ApiException(HttpStatus.CONFLICT, "Only a pending refund attempt can be marked failed");
        jdbc.update("UPDATE SELLER_ORDER_ADJUSTMENT_BATCHES SET STATUS='REFUND_READY',UPDATED_AT=? WHERE BATCH_ID=?", LocalDateTime.now(), batchId);
        event(batchId, seller.getUserId(), "SELLER", "REFUND_ATTEMPT_FAILED_CONFIRMED_NO_TRANSFER", status, "REFUND_READY", note);
        return sellerCase(batchId, seller.getSellerId(), true);
    }

    @Transactional
    public Map<String,Object> revealRefundDestination(String token, String batchId) {
        SellerEntity seller = approvedSeller(token);
        Map<String,Object> batch = one("SELECT STATUS,DESTINATION_TYPE,DESTINATION_CIPHERTEXT,DESTINATION_MASKED,UPDATED_AT FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE BATCH_ID=? AND SELLER_ID=? FOR UPDATE", batchId, seller.getSellerId());
        if (!Set.of("REFUND_READY","REFUND_PENDING").contains(str(batch,"STATUS")))
            throw new ApiException(HttpStatus.CONFLICT, "Refund destination is not available in the current state");
        String ciphertext = str(batch,"DESTINATION_CIPHERTEXT");
        if (ciphertext.isBlank()) throw new ApiException(HttpStatus.NOT_FOUND, "Refund destination has not been submitted by the buyer");
        event(batchId, seller.getUserId(), "SELLER", "REFUND_DESTINATION_VIEWED", str(batch,"STATUS"), str(batch,"STATUS"), "Seller explicitly opened buyer refund destination; full details are not included in list responses");
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("type", str(batch,"DESTINATION_TYPE"));
        result.put("masked", str(batch,"DESTINATION_MASKED"));
        result.put("updatedAt", batch.get("UPDATED_AT"));
        result.put("destinationVersion", destinationCrypto.version(ciphertext, batch.get("UPDATED_AT")));
        result.putAll(destinationCrypto.decrypt(ciphertext));
        return result;
    }

    private BigDecimal originalBuyerFee(String orderId, BigDecimal originalTotal,
                                         BigDecimal netProducts, BigDecimal delivery) {
        List<BigDecimal> fees = jdbc.queryForList(
                "SELECT BUYER_PLATFORM_FEE FROM ORDER_FINANCIAL_SNAPSHOTS WHERE ORDER_ID=?",
                BigDecimal.class, orderId);
        // Pre-snapshot orders can only be adjusted when products and delivery explain every cent.
        BigDecimal fee = fees.isEmpty() ? BigDecimal.ZERO : fees.getFirst();
        if (fee == null || fee.signum() < 0 || netProducts.add(delivery).add(fee).compareTo(originalTotal) != 0)
            throw new ApiException(HttpStatus.CONFLICT, "Reconcile the order's financial components before refunding");
        return fee;
    }

    private SellerEntity approvedSeller(String token) {
        SellerEntity seller = sellerService.getCurrentSeller(token);
        requireApproved(seller);
        if (seller.getUserId() == null || seller.getUserId().isBlank())
            throw new ApiException(HttpStatus.CONFLICT, "Seller profile is not linked to a verified account. Contact support.");
        return seller;
    }

    private void requireApproved(SellerEntity seller) {
        if (!"APPROVED".equalsIgnoreCase(seller.getStatus()))
            throw new ApiException(HttpStatus.FORBIDDEN, "An approved seller account is required");
    }

    private Map<String,Object> sellerCase(String batchId, String sellerId, boolean revealDestination) {
        Map<String,Object> row = one("SELECT BATCH_ID AS \"batchId\",ORDER_ID AS \"orderId\",BUYER_USER_ID AS \"buyerUserId\",STATUS AS \"status\",PAYMENT_METHOD AS \"paymentMethod\",ITEM_VALUE_REMOVED AS \"itemValueRemoved\",DELIVERY_FEE_REFUND AS \"deliveryFeeRefund\",BUYER_PLATFORM_FEE_REFUND AS \"buyerPlatformFeeRefund\",REFUND_AMOUNT AS \"refundAmount\",ADJUSTED_TOTAL_AMOUNT AS \"adjustedTotalAmount\",DESTINATION_TYPE AS \"destinationType\",DESTINATION_CIPHERTEXT AS \"destinationCiphertext\",DESTINATION_MASKED AS \"destinationMasked\",REFUND_REFERENCE AS \"refundReference\",REASON AS \"reason\",CREATED_AT AS \"createdAt\",UPDATED_AT AS \"updatedAt\" FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE BATCH_ID=? AND SELLER_ID=?", batchId, sellerId);
        Object ciphertext = row.remove("destinationCiphertext");
        if (ciphertext != null && !String.valueOf(ciphertext).isBlank())
            row.put("destinationVersion", destinationCrypto.version(String.valueOf(ciphertext), row.get("updatedAt")));
        row.put("items", jdbc.queryForList("SELECT A.ITEM_ID AS \"itemId\",OI.PRODUCT_ID AS \"productId\",P.TITLE AS \"title\",A.UNAVAILABLE_QUANTITY AS \"unavailableQuantity\",A.ITEM_VALUE_REMOVED AS \"itemValueRemoved\" FROM SELLER_ORDER_ADJUSTMENT_ITEMS A JOIN ORDER_ITEMS OI ON OI.ITEM_ID=A.ITEM_ID AND OI.ORDER_ID=A.ORDER_ID JOIN PRODUCTS P ON P.PRODUCT_ID=OI.PRODUCT_ID WHERE A.BATCH_ID=? ORDER BY A.ITEM_ID", batchId));
        return row;
    }

    private Map<String,Object> buyerCase(String batchId, String buyerId) {
        Map<String,Object> row = one("SELECT BATCH_ID AS \"batchId\",ORDER_ID AS \"orderId\",STATUS AS \"status\",PAYMENT_METHOD AS \"paymentMethod\",ITEM_VALUE_REMOVED AS \"itemValueRemoved\",DELIVERY_FEE_REFUND AS \"deliveryFeeRefund\",BUYER_PLATFORM_FEE_REFUND AS \"buyerPlatformFeeRefund\",REFUND_AMOUNT AS \"refundAmount\",ADJUSTED_TOTAL_AMOUNT AS \"adjustedTotalAmount\",DESTINATION_MASKED AS \"destinationMasked\",REFUND_REFERENCE AS \"refundReference\",REASON AS \"reason\",CREATED_AT AS \"createdAt\",UPDATED_AT AS \"updatedAt\" FROM SELLER_ORDER_ADJUSTMENT_BATCHES WHERE BATCH_ID=? AND BUYER_USER_ID=?", batchId, buyerId);
        row.put("items", jdbc.queryForList("SELECT A.ITEM_ID AS \"itemId\",OI.PRODUCT_ID AS \"productId\",P.TITLE AS \"title\",A.UNAVAILABLE_QUANTITY AS \"unavailableQuantity\",A.ITEM_VALUE_REMOVED AS \"itemValueRemoved\" FROM SELLER_ORDER_ADJUSTMENT_ITEMS A JOIN ORDER_ITEMS OI ON OI.ITEM_ID=A.ITEM_ID AND OI.ORDER_ID=A.ORDER_ID JOIN PRODUCTS P ON P.PRODUCT_ID=OI.PRODUCT_ID WHERE A.BATCH_ID=? ORDER BY A.ITEM_ID", batchId));
        return row;
    }

    private void queueBuyerNotice(String orderId, String email, String phone, String eventType, String message) {
        jdbc.update("INSERT INTO ADMIN_ORDER_NOTICE_OUTBOX (NOTICE_ID,ORDER_ID,RECIPIENT_EMAIL,RECIPIENT_PHONE,EVENT_TYPE,MESSAGE_TEXT,DELIVERY_STATUS,CREATED_AT) VALUES (?,?,?,?,?,?,'PENDING',?)",
                UUID.randomUUID().toString(), orderId, email, phone, eventType, message, LocalDateTime.now());
    }

    private void event(String batchId, String actor, String role, String type, String from, String to, String details) {
        jdbc.update("INSERT INTO SELLER_ORDER_ADJUSTMENT_EVENTS (EVENT_ID,BATCH_ID,ACTOR_USER_ID,ACTOR_ROLE,EVENT_TYPE,FROM_STATUS,TO_STATUS,DETAILS,CREATED_AT) VALUES (?,?,?,?,?,?,?,?,?)",
                "OAE-" + UUID.randomUUID().toString().replace("-","").substring(0,20).toUpperCase(Locale.ROOT),
                batchId, actor, role, type, from, to, clean(details, 1000), LocalDateTime.now());
    }

    private Map<String,Object> one(String sql, Object... args) {
        try { return jdbc.queryForMap(sql, args); }
        catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Order adjustment was not found");
        }
    }
    private String str(Map<String,Object> row, String key) { Object value=row.get(key); return value==null?"":String.valueOf(value); }
    private BigDecimal decimal(Object value) { return value instanceof BigDecimal b ? b : value==null?BigDecimal.ZERO:new BigDecimal(String.valueOf(value)); }
    private int integer(Object value) {
        try {
            if (value == null) throw new NumberFormatException("null");
            return new BigDecimal(String.valueOf(value)).intValueExact();
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Quantity values must be whole numbers");
        }
    }
    private String requestText(Map<String,Object> request, String key) {
        Object value = request.get(key);
        if (value == null) return "";
        if (!(value instanceof String text)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Refund destination " + key + " must be text");
        }
        return text.trim();
    }
    private String clean(String value, int max) { String v=value==null?"":value.trim(); return v.substring(0,Math.min(v.length(),max)); }
    private String maskUpi(String value) { int at=value.indexOf('@'); return value.substring(0,Math.min(2,at)) + "****" + value.substring(at); }
}
