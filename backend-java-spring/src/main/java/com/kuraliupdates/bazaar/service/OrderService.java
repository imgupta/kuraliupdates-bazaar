package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.util.Strings;

import com.kuraliupdates.bazaar.dto.order.OrderPlacementResponse;
import com.kuraliupdates.bazaar.dto.order.OrderResponse;
import com.kuraliupdates.bazaar.dto.order.PlaceOrderRequest;
import com.kuraliupdates.bazaar.dto.order.MultiSellerCheckoutRequest;
import com.kuraliupdates.bazaar.dto.order.OrderItemRequest;
import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.OrderItemEntity;
import com.kuraliupdates.bazaar.entity.ProductEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import com.kuraliupdates.bazaar.repository.ProductRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository orderRepository;
    private final SellerRepository sellerRepository;
    private final ProductRepository productRepository;
    private final JdbcTemplate jdbc;
    private final DeliveryConfigurationService deliveryConfigurationService;
    private final GoogleRoutesService googleRoutesService;
    private final SellerDirectPaymentService sellerDirectPaymentService;
    private final SellerCommercialLedgerService sellerCommercialLedgerService;
    private final OrderFinancialSnapshotService orderFinancialSnapshotService;
    private final SecureRandom random = new SecureRandom();

    /** Creates seller-owned suborders under one transaction; any seller failure rolls back the entire checkout. */
    @Transactional
    public com.kuraliupdates.bazaar.dto.order.MultiSellerOrderPlacementResponse placeMultiSellerOrder(
            MultiSellerCheckoutRequest request, UserEntity buyer, String e2eRunId) {
        return placeMultiSellerOrder(request, buyer, e2eRunId, null);
    }

    @Transactional
    public com.kuraliupdates.bazaar.dto.order.MultiSellerOrderPlacementResponse placeMultiSellerOrder(
            MultiSellerCheckoutRequest request, UserEntity buyer, String e2eRunId, String idempotencyKey) {
        requireBuyer(buyer);
        String requestHash = requestHash(request);
        var previous = findPreviousCheckout(idempotencyKey, buyer.getUserId(), requestHash);
        if (previous != null) {
            String groupId = (String) previous.get("CHECKOUT_GROUP_ID");
            if (groupId == null) throw new ApiException(HttpStatus.CONFLICT, "Checkout idempotency record is incomplete; retry with the same key");
            List<OrderEntity> existing = orderRepository.findLockedByCheckoutGroupId(groupId);
            if (existing.isEmpty() || buyer.getUserId() == null ||
                    existing.stream().anyMatch(o -> !buyer.getUserId().equals(o.getBuyerUserId()))) {
                throw new ApiException(HttpStatus.CONFLICT, "Previously created checkout could not be reloaded");
            }
            boolean storePickup = !existing.isEmpty() && existing.stream()
                    .allMatch(o -> "STORE_PICKUP".equalsIgnoreCase(o.getFulfilmentMode()));
            return new com.kuraliupdates.bazaar.dto.order.MultiSellerOrderPlacementResponse(groupId,
                    existing.stream().map(o -> new OrderPlacementResponse(OrderResponse.from(o),
                            storePickup ? o.getDeliveryOtp() : "")).toList());
        }
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Checkout request is required");
        }
        if (request.paymentMethod() == null || !Set.of("COD", "UPI").contains(request.paymentMethod().trim().toUpperCase(Locale.ROOT))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Select Cash on Delivery or seller-direct UPI.");
        }
        String fulfilmentMode = request.fulfilmentMode() == null ? "DELIVERY" : request.fulfilmentMode().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("DELIVERY", "STORE_PICKUP").contains(fulfilmentMode)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Fulfilment mode must be DELIVERY or STORE_PICKUP");
        }
        if ("STORE_PICKUP".equals(fulfilmentMode)) {
            if (!deliveryConfigurationService.isStorePickupEnabled()) {
                throw new ApiException(HttpStatus.CONFLICT, "Store pickup is currently disabled");
            }
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "At least one order item is required");
        }
        Map<String, List<OrderItemRequest>> bySeller = new TreeMap<>();
        for (OrderItemRequest item : request.items()) {
            if (item.productId() == null || item.productId().isBlank() || item.quantity() == null || item.quantity() <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Each order item needs a product and positive quantity");
            }
            // Resolve seller grouping without acquiring row locks in cart order. The authoritative
            // stock/price pass below locks every product in deterministic product-ID order.
            ProductEntity product = productRepository.findById(item.productId().trim())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found: " + item.productId()));
            if (product.getSeller() == null || !"APPROVED".equalsIgnoreCase(product.getSeller().getStatus())) {
                throw new ApiException(HttpStatus.CONFLICT, "Product seller is not approved");
            }
            enforceComplaintSellerEligibility(product.getSeller().getSellerId());
            if (!"STORE_PICKUP".equals(fulfilmentMode)) {
                validateSellerDeliveryRadius(product.getSeller(), request.deliveryLatitude(), request.deliveryLongitude());
            }
            bySeller.computeIfAbsent(product.getSeller().getSellerId(), ignored -> new ArrayList<>()).add(item);
        }
        int maxSellers = deliveryConfigurationService.maxSellersPerBatch();
        if (bySeller.size() > maxSellers) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A checkout can contain products from at most " + maxSellers + " stores");
        }
        String checkoutGroupId = "CHK-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase(Locale.ROOT);
        List<OrderPlacementResponse> placed = new ArrayList<>();
        List<OrderEntity> savedOrders = new ArrayList<>();
        for (Map.Entry<String, List<OrderItemRequest>> group : bySeller.entrySet()) {
            PlaceOrderRequest sellerRequest = new PlaceOrderRequest(
                    buyer.getName(), buyer.getPhone(), buyer.getEmail(), request.deliveryAddress(),
                    request.deliveryLocality(), group.getKey(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                    BigDecimal.ZERO, request.paymentMethod(), request.distanceKm(), request.deliveryLatitude(),
                    request.deliveryLongitude(), request.deliveryPlaceId(), group.getValue(), null, null);
            OrderPlacementResponse result = placeOrder(sellerRequest, buyer, e2eRunId, null, false);
            OrderEntity saved = orderRepository.findById(result.order().orderId())
                    .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Created seller order could not be reloaded"));
            saved.setCheckoutGroupId(checkoutGroupId);
            saved.setFulfilmentStatus("AWAITING_SELLER_ACCEPTANCE");
            saved.setFulfilmentMode(fulfilmentMode);
            if ("STORE_PICKUP".equals(fulfilmentMode)) {
                saved.setEstimatedDeliveryMins(null);
                saved.setDeliveryFee(BigDecimal.ZERO);
                saved.setIsFreeDelivery(1);
                saved.setTotalAmount(saved.getSubtotal().subtract(
                        saved.getBillDiscountAmount() == null ? BigDecimal.ZERO : saved.getBillDiscountAmount())
                        .subtract(saved.getCouponDiscountAmount() == null ? BigDecimal.ZERO : saved.getCouponDiscountAmount())
                        .setScale(2, RoundingMode.HALF_UP));
                saved.setDistanceKm(BigDecimal.ZERO);
                saved.setRiderPayoutSnapshot(BigDecimal.ZERO);
                saved.setRiderPayoutSnapshottedAt(LocalDateTime.now());
                snapshotDeliveryEconomics(saved, BigDecimal.ZERO, null);
            } else {
                saved.setRiderPayoutSnapshot(null);
                saved.setRiderPayoutSnapshottedAt(null);
            }
            orderRepository.save(saved);
            savedOrders.add(saved);
            placed.add(result);
        }
        if ("DELIVERY".equals(fulfilmentMode)) {
            // A combined rider trip is verified with one buyer-facing OTP. Each
            // seller order keeps its own row, but all rows in this delivery group
            // must share the same handover secret for atomic group completion.
            applySharedDeliveryOtp(savedOrders, String.format("%04d", random.nextInt(10000)));
            // Ignore client-supplied per-order distance values for group routing.
            // Only a server-verified Routes API result may become a reusable snapshot.
            savedOrders.forEach(order -> order.setDistanceKm(null));
            BigDecimal baseFee = deliveryConfigurationService.customerBaseFee();
            BigDecimal perKmFee = deliveryConfigurationService.customerPerKmFee();
            BigDecimal roadKm = googleRoutesService.calculateCombinedRouteKm(savedOrders);
            BigDecimal routeForLimit = roadKm != null ? roadKm : approximateCombinedRouteKm(savedOrders);
            // Snapshot the verified road distance on the first sub-order so the
            // delivery claim flow can reuse it instead of calling Routes API twice.
            if (roadKm != null && !savedOrders.isEmpty()) {
                savedOrders.get(0).setDistanceKm(roadKm);
                for (int i = 1; i < savedOrders.size(); i++) {
                    savedOrders.get(i).setDistanceKm(BigDecimal.ZERO);
                }
            }
            if (routeForLimit == null && savedOrders.size() > 1) {
                throw new ApiException(HttpStatus.CONFLICT, "Combined seller route cannot be verified. Choose sellers with verified locations or use separate checkouts.");
            }
            if (routeForLimit != null && routeForLimit.compareTo(deliveryConfigurationService.maxRouteKm()) > 0) {
                throw new ApiException(HttpStatus.CONFLICT, "Combined seller pickup route exceeds the configured delivery route limit");
            }
            BigDecimal checkoutDeliveryFee = baseFee;
            if (routeForLimit != null) checkoutDeliveryFee = checkoutDeliveryFee.add(routeForLimit.multiply(perKmFee));
            checkoutDeliveryFee = checkoutDeliveryFee.setScale(2, RoundingMode.HALF_UP);
            BigDecimal totalSellerSubtotal = savedOrders.stream()
                    .map(o -> o.getSubtotal() == null ? BigDecimal.ZERO : o.getSubtotal())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal commissionRate = deliveryConfigurationService.deliveryCommissionRate();
            BigDecimal allocatedSoFar = BigDecimal.ZERO;
            for (int i = 0; i < savedOrders.size(); i++) {
                OrderEntity saved = savedOrders.get(i);
                BigDecimal allocatedFee = DeliveryEconomicsCalculator.deliveryShare(checkoutDeliveryFee,
                        checkoutDeliveryFee.subtract(allocatedSoFar), saved.getSubtotal(), totalSellerSubtotal,
                        i == savedOrders.size() - 1);
                allocatedSoFar = allocatedSoFar.add(allocatedFee);
                snapshotDeliveryEconomics(saved, allocatedFee, commissionRate);
                BigDecimal sellerFreeDeliveryThreshold = saved.getSeller().getMinOrderForFreeDelivery() == null
                        ? BigDecimal.valueOf(499) : saved.getSeller().getMinOrderForFreeDelivery();
                BigDecimal buyerDeliveryFee = saved.getSubtotal().compareTo(sellerFreeDeliveryThreshold) >= 0
                        ? BigDecimal.ZERO.setScale(2) : allocatedFee;
                saved.setDeliveryFee(buyerDeliveryFee);
                saved.setIsFreeDelivery(buyerDeliveryFee.signum() == 0 ? 1 : 0);
                BigDecimal discounts = (saved.getBillDiscountAmount() == null ? BigDecimal.ZERO : saved.getBillDiscountAmount())
                        .add(saved.getCouponDiscountAmount() == null ? BigDecimal.ZERO : saved.getCouponDiscountAmount());
                saved.setTotalAmount(saved.getSubtotal().subtract(discounts).add(buyerDeliveryFee).setScale(2, RoundingMode.HALF_UP));
            }
            orderRepository.saveAll(savedOrders);
        }
        BigDecimal fee = confirmedFee(request.expectedBuyerPlatformFee(), request.expectedQuote(), savedOrders.size());
        for (OrderEntity saved : savedOrders) {
            applyBuyerPlatformFee(saved, fee);
            sellerDirectPaymentService.updateOrderAmount(saved);
        }
        placed.clear();
        for (OrderEntity saved : savedOrders) {
            String pickupOtp = "STORE_PICKUP".equals(fulfilmentMode)
                    ? Objects.toString(saved.getDeliveryOtp(), "") : "";
            placed.add(new OrderPlacementResponse(OrderResponse.from(saved), pickupOtp));
        }
        if (request.expectedQuote() != null) request.expectedQuote().verify(placed);
        storeCheckoutRequest(idempotencyKey, buyer.getUserId(), requestHash, null, checkoutGroupId);
        return new com.kuraliupdates.bazaar.dto.order.MultiSellerOrderPlacementResponse(checkoutGroupId, List.copyOf(placed));
    }

    private void snapshotDeliveryEconomics(OrderEntity order, BigDecimal sellerCharge, BigDecimal commissionRate) {
        DeliveryEconomicsCalculator.Snapshot snapshot =
                DeliveryEconomicsCalculator.snapshot(sellerCharge, commissionRate);
        order.setSellerDeliveryChargeSnapshot(snapshot.sellerCharge());
        order.setKuDeliveryCommissionRateSnapshot(snapshot.commissionRate());
        order.setKuDeliveryCommissionSnapshot(snapshot.kuCommission());
        order.setRiderPayoutAmountSnapshot(snapshot.riderPayout());
        order.setDeliveryEconomicsStatus(snapshot.status());
    }

    static void applySharedDeliveryOtp(List<OrderEntity> orders, String otp) {
        if (otp == null || !otp.matches("\\d{4}")) {
            throw new IllegalArgumentException("A shared delivery OTP must be four digits");
        }
        orders.forEach(order -> order.setDeliveryOtp(otp));
    }

    @Transactional
    public OrderPlacementResponse placeOrder(PlaceOrderRequest request, UserEntity buyer) {
        return placeOrder(request, buyer, null);
    }

    @Transactional
    public OrderPlacementResponse placeOrder(PlaceOrderRequest request, UserEntity buyer, String e2eRunId) {
        return placeOrder(request, buyer, e2eRunId, null, true);
    }

    @Transactional
    public OrderPlacementResponse placeOrder(PlaceOrderRequest request, UserEntity buyer, String e2eRunId, String idempotencyKey) {
        return placeOrder(request, buyer, e2eRunId, idempotencyKey, true);
    }

    @Transactional
    public OrderPlacementResponse placeOrder(PlaceOrderRequest request, UserEntity buyer, String e2eRunId, String idempotencyKey, boolean enforceDeliveryRadius) {
        requireBuyer(buyer);
        var previous = findPreviousCheckout(idempotencyKey, buyer.getUserId(), requestHash(request));
        if (previous != null) {
            String orderId = (String) previous.get("ORDER_ID");
            if (orderId == null) throw new ApiException(HttpStatus.CONFLICT, "Checkout idempotency record is incomplete; retry with the same key");
            OrderEntity existing = orderRepository.findLockedByOrderId(orderId)
                    .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "Previously created order could not be reloaded"));
            if (buyer.getUserId() == null || !buyer.getUserId().equals(existing.getBuyerUserId())
                    || existing.getCheckoutGroupId() != null) {
                throw new ApiException(HttpStatus.CONFLICT, "Previously created order could not be reloaded");
            }
            return new OrderPlacementResponse(OrderResponse.from(existing), "");
        }
        if (request.paymentMethod() == null || !Set.of("COD", "UPI").contains(request.paymentMethod().trim().toUpperCase(Locale.ROOT))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Select Cash on Delivery or seller-direct UPI.");
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "At least one order item is required");
        }

        Map<String, Integer> quantities = new TreeMap<>();
        Map<String, String> acceptedOffers = new HashMap<>();
        Map<String, BigDecimal> clientNegotiatedPrices = new HashMap<>();
        for (OrderItemRequest item : request.items()) {
            if (item.quantity() == null || item.quantity() <= 0 || item.productId() == null || item.productId().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Each order item needs a product and positive quantity");
            }
            String productId = item.productId().trim();
            quantities.merge(productId, item.quantity(), Math::addExact);
            if (item.acceptedOfferId() != null && !item.acceptedOfferId().isBlank()) {
                String previousAcceptedOfferId = acceptedOffers.putIfAbsent(productId, item.acceptedOfferId().trim());
                if (previousAcceptedOfferId != null && !previousAcceptedOfferId.equals(item.acceptedOfferId().trim())) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "A cart item cannot use multiple accepted bargain offers");
                }
            }
            if (item.negotiatedPrice() != null) clientNegotiatedPrices.put(productId, item.negotiatedPrice());
        }

        List<ProductEntity> products = new ArrayList<>();
        String sellerId = null;
        BigDecimal itemSubtotal = BigDecimal.ZERO;
        List<OrderItemEntity> orderItems = new ArrayList<>();

        // Lock product rows in deterministic ID order to prevent overselling and reduce deadlock risk.
        for (Map.Entry<String, Integer> entry : quantities.entrySet()) {
            ProductEntity product = productRepository.findLockedByProductId(entry.getKey())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found: " + entry.getKey()));
            SellerEntity productSeller = product.getSeller();
            if (productSeller == null || !"APPROVED".equalsIgnoreCase(productSeller.getStatus())) {
                throw new ApiException(HttpStatus.CONFLICT, "Product seller is not approved");
            }
            if (Boolean.FALSE.equals(productSeller.getStoreOpen())) {
                throw new ApiException(HttpStatus.CONFLICT, "This store is currently closed and is not accepting new orders");
            }
            if (sellerId == null) sellerId = productSeller.getSellerId();
            if (!sellerId.equals(productSeller.getSellerId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "A single order can contain products from one seller only");
            }
            int available = product.getStock() == null ? 0 : product.getStock();
            if (available < entry.getValue()) {
                throw new ApiException(HttpStatus.CONFLICT, "Insufficient stock for product " + product.getTitle());
            }
            BigDecimal unitPrice = catalogPrice(product);
            String acceptedOfferId = acceptedOffers.get(entry.getKey());
            BigDecimal negotiatedPrice = null;
            if (acceptedOfferId != null) {
                negotiatedPrice = jdbc.query(
                        "SELECT m.OFFER_PRICE FROM CHAT_MESSAGES m JOIN NEGOTIATION_CHATS c ON c.CHAT_ID=m.CHAT_ID WHERE m.MESSAGE_ID=? AND m.OFFER_STATUS='ACCEPTED' AND c.PRODUCT_ID=? AND c.SELLER_ID=? AND LOWER(c.BUYER_EMAIL)=? AND c.CURRENT_AGREED_PRICE=m.OFFER_PRICE AND c.BARGAIN_STATUS='ACCEPTED' AND c.EXPIRES_AT IS NULL",
                        rs -> rs.next() ? rs.getBigDecimal(1) : null,
                        acceptedOfferId, product.getProductId(), productSeller.getSellerId(),
                        buyer.getEmail() == null ? "" : OrderBuyerAccessPolicy.normalizedEmail(buyer.getEmail()));
                if (negotiatedPrice == null || (clientNegotiatedPrices.containsKey(entry.getKey())
                        && clientNegotiatedPrices.get(entry.getKey()).compareTo(negotiatedPrice) != 0)) {
                    throw new ApiException(HttpStatus.CONFLICT, "The negotiated price is no longer valid. Reopen the chat and add the accepted offer to your cart again.");
                }
            } else {
                // Serialize standard-price checkout against seller acceptance. A late
                // approval cannot change the price of an order already being placed.
                List<String> pendingChats = jdbc.query(
                        "SELECT CHAT_ID FROM NEGOTIATION_CHATS WHERE PRODUCT_ID=? AND LOWER(BUYER_EMAIL)=? AND BARGAIN_STATUS IN ('PENDING_SELLER','PENDING_BUYER') FOR UPDATE",
                        (rs, row) -> rs.getString(1), entry.getKey(),
                        buyer.getEmail() == null ? "" : OrderBuyerAccessPolicy.normalizedEmail(buyer.getEmail()));
                if (pendingChats != null) for (String pendingChatId : pendingChats) {
                    jdbc.update("UPDATE NEGOTIATION_CHATS SET BARGAIN_STATUS='CLOSED_PURCHASED', EXPIRES_AT=NULL, CLOSED_AT=?, LAST_UPDATED=? WHERE CHAT_ID=? AND BARGAIN_STATUS IN ('PENDING_SELLER','PENDING_BUYER')",
                            Timestamp.valueOf(LocalDateTime.now()), Timestamp.valueOf(LocalDateTime.now()), pendingChatId);
                }
                if (clientNegotiatedPrices.containsKey(entry.getKey())) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Negotiated cart price must reference a seller-accepted offer. Reopen bargaining chat and add the accepted offer again.");
                }
            }
            if (negotiatedPrice != null) unitPrice = negotiatedPrice;
            if (unitPrice == null || unitPrice.signum() <= 0) {
                throw new ApiException(HttpStatus.CONFLICT, "Product has an invalid selling price");
            }
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(entry.getValue())).setScale(2, RoundingMode.HALF_UP);
            itemSubtotal = itemSubtotal.add(lineTotal);
            orderItems.add(OrderItemEntity.builder()
                    .itemId("ITEM-" + UUID.randomUUID().toString().substring(0, 12))
                    .product(product)
                    .quantity(entry.getValue())
                    .unitPrice(unitPrice)
                    .negotiatedPrice(negotiatedPrice)
                    .totalPrice(lineTotal)
                    .build());
            products.add(product);
        }

        SellerEntity seller = sellerRepository.findById(sellerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Seller not found"));
        if ("COD".equalsIgnoreCase(request.paymentMethod()) && !Boolean.TRUE.equals(seller.getCodEnabled())) {
            throw new ApiException(HttpStatus.CONFLICT, "Cash on Delivery is not enabled by this seller. Choose seller-direct UPI.");
        }
        if (enforceDeliveryRadius) {
            validateSellerDeliveryRadius(seller, request.deliveryLatitude(), request.deliveryLongitude());
        }
        BigDecimal freeDeliveryThreshold = seller.getMinOrderForFreeDelivery() == null
                ? BigDecimal.valueOf(499) : seller.getMinOrderForFreeDelivery();
        BigDecimal deliveryFee = itemSubtotal.compareTo(freeDeliveryThreshold) >= 0
                ? BigDecimal.ZERO
                : (seller.getBaseDeliveryFee() == null ? BigDecimal.valueOf(35) : seller.getBaseDeliveryFee());
        BigDecimal total = itemSubtotal.add(deliveryFee).setScale(2, RoundingMode.HALF_UP);

        LocalDateTime now = LocalDateTime.now();
        OrderEntity order = OrderEntity.builder()
                .orderId("ORD-KUR-" + UUID.randomUUID().toString().substring(0, 8))
                .buyerName(buyer.getName())
                .buyerPhone(buyer.getPhone())
                .buyerEmail(buyer.getEmail() == null ? null : buyer.getEmail().trim().toLowerCase())
                .buyerUserId(buyer.getUserId())
                .deliveryAddress(request.deliveryAddress().trim())
                .deliveryLocality(request.deliveryLocality().trim())
                .deliveryLatitude(request.deliveryLatitude() == null ? null : BigDecimal.valueOf(request.deliveryLatitude()))
                .deliveryLongitude(request.deliveryLongitude() == null ? null : BigDecimal.valueOf(request.deliveryLongitude()))
                .deliveryPlaceId(Strings.trim(request.deliveryPlaceId()))
                .seller(seller)
                .fulfilmentMode("DELIVERY")
                .subtotal(itemSubtotal)
                .billDiscountAmount(BigDecimal.ZERO)
                .couponDiscountAmount(BigDecimal.ZERO)
                .deliveryFee(deliveryFee)
                .isFreeDelivery(deliveryFee.signum() == 0 ? 1 : 0)
                .totalAmount(total)
                .paymentMethod(request.paymentMethod().trim())
                .paymentStatus("PENDING_COD")
                .status("PLACED")
                .deliveryOtp(String.format("%04d", random.nextInt(10000)))
                .distanceKm(request.distanceKm())
                .estimatedDeliveryMins(deliveryConfigurationService.estimatedDeliveryMins())
                .e2eRunId(e2eRunId)
                .placedAt(now)
                .updatedAt(now)
                .items(orderItems)
                .build();

        // Reserve stock in the same transaction as order + item persistence.
        for (int i = 0; i < products.size(); i++) {
            ProductEntity product = products.get(i);
            int quantity = quantities.get(product.getProductId());
            product.setStock(product.getStock() - quantity);
        }
        orderItems.forEach(item -> item.setOrder(order));
        OrderEntity saved = orderRepository.saveAndFlush(order);
        // Standalone checkout uses the same server-side route tariff as multi-seller checkout.
        // The seller-funded liability is independent of the buyer's free-delivery threshold.
        if (enforceDeliveryRadius) {
            // Do not trust client-supplied distance for delivery pricing or payout.
            saved.setDistanceKm(null);
            BigDecimal roadKm = googleRoutesService.calculateCombinedRouteKm(List.of(saved));
            if (roadKm == null) roadKm = approximateCombinedRouteKm(List.of(saved));
            if (roadKm != null) saved.setDistanceKm(roadKm);
            BigDecimal routeCharge = deliveryConfigurationService.customerBaseFee();
            if (roadKm != null) routeCharge = routeCharge.add(
                    roadKm.multiply(deliveryConfigurationService.customerPerKmFee()));
            routeCharge = routeCharge.setScale(2, RoundingMode.HALF_UP);
            BigDecimal buyerDeliveryFee = itemSubtotal.compareTo(freeDeliveryThreshold) >= 0
                    ? BigDecimal.ZERO.setScale(2) : routeCharge;
            saved.setDeliveryFee(buyerDeliveryFee);
            saved.setIsFreeDelivery(buyerDeliveryFee.signum() == 0 ? 1 : 0);
            BigDecimal discounts = (saved.getBillDiscountAmount() == null ? BigDecimal.ZERO : saved.getBillDiscountAmount())
                    .add(saved.getCouponDiscountAmount() == null ? BigDecimal.ZERO : saved.getCouponDiscountAmount());
            saved.setTotalAmount(saved.getSubtotal().subtract(discounts).add(buyerDeliveryFee)
                    .setScale(2, RoundingMode.HALF_UP));
            snapshotDeliveryEconomics(saved, routeCharge, deliveryConfigurationService.deliveryCommissionRate());
            saved = orderRepository.saveAndFlush(saved);
        }
        if (enforceDeliveryRadius) applyBuyerPlatformFee(saved, confirmedFee(request.expectedBuyerPlatformFee(), request.expectedQuote(), 1));
        if (request.expectedQuote() != null) {
            request.expectedQuote().verify(List.of(new OrderPlacementResponse(OrderResponse.from(saved), "")));
        }
        storeCheckoutRequest(idempotencyKey, buyer.getUserId(), requestHash(request), saved.getOrderId(), null);
        // UPI instructions are snapshotted only from an admin-verified active seller destination.
        // The payment record is seller-specific; no funds pass through KuraliUpdates.
        sellerDirectPaymentService.createForOrder(saved, buyer.getUserId());
        // A successfully placed order consumes the accepted bargain. Keep the
        // conversation as history, but close it for both buyer and seller inboxes.
        for (Map.Entry<String, String> accepted : acceptedOffers.entrySet()) {
            jdbc.update("UPDATE NEGOTIATION_CHATS SET BARGAIN_STATUS='CLOSED_PURCHASED', EXPIRES_AT=NULL, CLOSED_AT=?, LAST_UPDATED=? "
                            + "WHERE PRODUCT_ID=? AND LOWER(BUYER_EMAIL)=? AND BARGAIN_STATUS='ACCEPTED' "
                            + "AND EXISTS (SELECT 1 FROM CHAT_MESSAGES m WHERE m.CHAT_ID=NEGOTIATION_CHATS.CHAT_ID "
                            + "AND m.MESSAGE_ID=? AND m.OFFER_STATUS='ACCEPTED')",
                    Timestamp.valueOf(now), Timestamp.valueOf(now), accepted.getKey(),
                    buyer.getEmail() == null ? "" : buyer.getEmail().trim().toLowerCase(Locale.ROOT), accepted.getValue());
        }
        return new OrderPlacementResponse(OrderResponse.from(saved), "");
    }

    /** Cancels every seller order in the buyer's checkout group as one inventory transaction. */
    @Transactional
    public OrderResponse cancelOrderForBuyer(String orderId, UserEntity buyer) {
        if (buyer == null || (buyer.getUserId() == null && (buyer.getEmail() == null || buyer.getEmail().isBlank()))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated buyer session is required");
        }
        // Read only to discover the group key. For a checkout group, acquire all
        // order locks in the repository's stable placedAt order; never lock one
        // arbitrary member first, or two concurrent cancellations can deadlock.
        OrderEntity snapshot = orderRepository.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        List<OrderEntity> group;
        OrderEntity requested;
        if (snapshot.getCheckoutGroupId() == null || snapshot.getCheckoutGroupId().isBlank()) {
            requested = orderRepository.findLockedByOrderId(orderId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
            group = List.of(requested);
        } else {
            group = orderRepository.findLockedByCheckoutGroupId(snapshot.getCheckoutGroupId());
            requested = group == null ? null : group.stream()
                    .filter(order -> orderId.equals(order.getOrderId())).findFirst().orElse(null);
            if (requested == null) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Order not found");
            }
        }
        if (!OrderBuyerAccessPolicy.owns(requested, buyer)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Order not found");
        }
        if (group == null || group.isEmpty()
                || group.stream().anyMatch(order -> !OrderBuyerAccessPolicy.owns(order, buyer))) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Order not found");
        }
        if (group.stream().allMatch(order -> "CANCELLED".equalsIgnoreCase(order.getStatus()))) {
            return OrderResponse.from(requested);
        }

        Map<String, Integer> restoreQuantities = new TreeMap<>();
        for (OrderEntity order : group) {
            String status = order.getStatus() == null ? "" : order.getStatus().trim().toUpperCase(Locale.ROOT);
            // A seller may already have cancelled one suborder in this checkout.
            // Its stock was restored by that command, so leave it untouched and
            // continue only if every remaining suborder is still cancellable.
            if ("CANCELLED".equals(status)) {
                continue;
            }
            if (!Set.of("PLACED", "ACCEPTED_BY_SELLER").contains(status)) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Checkout can no longer be cancelled after seller fulfilment or delivery has started");
            }
            if ("PAID".equalsIgnoreCase(order.getPaymentStatus())) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Paid orders require the refund workflow and cannot be cancelled yet");
            }
            if (order.getDeliveryAgent() != null || order.getCombinedDeliveryBatchId() != null) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Checkout cannot be cancelled after delivery assignment");
            }
            if (order.getItems() == null || order.getItems().isEmpty()) {
                throw new ApiException(HttpStatus.CONFLICT, "Cannot cancel an order without its inventory items");
            }
            for (OrderItemEntity item : order.getItems()) {
                if (item.getProduct() == null || item.getProduct().getProductId() == null
                        || item.getQuantity() == null || item.getQuantity() <= 0) {
                    throw new ApiException(HttpStatus.CONFLICT,
                            "Cannot restore inventory because an order item is incomplete");
                }
                try {
                    restoreQuantities.merge(item.getProduct().getProductId(), item.getQuantity(), Math::addExact);
                } catch (ArithmeticException overflow) {
                    throw new ApiException(HttpStatus.CONFLICT,
                            "Cannot restore inventory because the quantity would overflow");
                }
            }
        }

        // All stock rows are locked in stable key order, and every group order is
        // changed in this transaction. A missing product or overflow rolls back all.
        for (Map.Entry<String, Integer> entry : restoreQuantities.entrySet()) {
            ProductEntity product = productRepository.findLockedByProductId(entry.getKey())
                    .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT,
                            "Cannot restore inventory because a product no longer exists"));
            int stock = product.getStock() == null ? 0 : product.getStock();
            try {
                product.setStock(Math.addExact(stock, entry.getValue()));
            } catch (ArithmeticException overflow) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Cannot restore inventory because the stock quantity would overflow");
            }
        }
        LocalDateTime now = LocalDateTime.now();
        for (OrderEntity order : group) {
            if ("CANCELLED".equalsIgnoreCase(order.getStatus())) {
                continue;
            }
            sellerDirectPaymentService.cancelUnpaidPaymentForOrder(order.getOrderId());
            if ("UPI".equalsIgnoreCase(order.getPaymentMethod()) && !"PAID".equalsIgnoreCase(order.getPaymentStatus())) {
                order.setPaymentStatus("CANCELLED");
            }
            order.setStatus("CANCELLED");
            order.setFulfilmentStatus("CANCELLED");
            // COD has not been collected; retain PENDING_COD. Order and fulfilment
            // status carry the cancellation state without violating the payment-state contract.
            order.setUpdatedAt(now);
        }
        orderRepository.saveAll(group);
        return OrderResponse.from(group.stream()
                .filter(order -> order.getOrderId().equals(orderId))
                .findFirst().orElse(requested));
    }

    @Transactional
    public OrderResponse confirmStorePickup(String orderId, String otp, UserEntity buyer) {
        if (buyer == null || (buyer.getUserId() == null && buyer.getEmail() == null)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the owning buyer can confirm store pickup");
        }
        if (otp == null || !otp.matches("\\d{4}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Pickup OTP must be 4 digits");
        }
        OrderEntity order = orderRepository.findLockedByOrderId(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!OrderBuyerAccessPolicy.owns(order, buyer)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Order not found");
        }
        if (!"STORE_PICKUP".equalsIgnoreCase(order.getFulfilmentMode())) {
            throw new ApiException(HttpStatus.CONFLICT, "This order is not configured for store pickup");
        }
        if (!"READY_FOR_PICKUP".equals(order.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "The seller has not marked this order ready for pickup");
        }
        if (!otp.equals(order.getDeliveryOtp())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid pickup OTP");
        }
        LocalDateTime deliveredAt=LocalDateTime.now();
        if ("UPI".equalsIgnoreCase(order.getPaymentMethod())
                && !"PAID".equalsIgnoreCase(order.getPaymentStatus())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "The seller must confirm the UPI payment before pickup can be completed");
        }
        order.setStatus("DELIVERED");
        order.setDeliveredAt(deliveredAt);
        order.setFulfilmentStatus("PICKED_UP_BY_BUYER");
        if ("COD".equalsIgnoreCase(order.getPaymentMethod())) order.setPaymentStatus("PAID");
        order.setUpdatedAt(deliveredAt);
        OrderEntity completed=orderRepository.save(order);
        sellerCommercialLedgerService.accrueCommission(completed,deliveredAt);
        return OrderResponse.from(completed);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> history(UserEntity buyer) {
        requireBuyer(buyer);
        if (buyer.getUserId() != null && !buyer.getUserId().isBlank()) {
            return orderRepository.findByBuyerUserIdOrderByPlacedAtDesc(buyer.getUserId())
                    .stream().map(OrderResponse::from).toList();
        }
        if (buyer.getEmail() == null || buyer.getEmail().isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated buyer session is required");
        }
        return orderRepository.findByBuyerEmail(buyer.getEmail().trim().toLowerCase(Locale.ROOT))
                .stream().map(OrderResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse trackForBuyer(String orderId, UserEntity buyer) {
        if (buyer == null || (buyer.getUserId() == null && (buyer.getEmail() == null || buyer.getEmail().isBlank()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the owning buyer can track this order");
        }
        OrderEntity order = orderRepository.findById(orderId)
                .filter(candidate -> OrderBuyerAccessPolicy.owns(candidate, buyer))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        return OrderResponse.from(order);
    }

    BigDecimal approximateCombinedRouteKm(List<OrderEntity> orders) {
        if (orders == null || orders.isEmpty()) return null;
        OrderEntity first = orders.get(0);
        if (first.getDeliveryLatitude() == null || first.getDeliveryLongitude() == null) return null;
        List<SellerEntity> remaining = new ArrayList<>();
        for (OrderEntity order : orders) {
            SellerEntity seller = order.getSeller();
            if (seller == null || !Boolean.TRUE.equals(seller.getLocationVerified())
                    || seller.getLatitude() == null || seller.getLongitude() == null) return null;
            remaining.add(seller);
        }
        double latitude = remaining.remove(0).getLatitude().doubleValue();
        double longitude = orders.get(0).getSeller().getLongitude().doubleValue();
        double total = 0;
        while (!remaining.isEmpty()) {
            int nearestIndex = 0;
            double nearestDistance = Double.MAX_VALUE;
            for (int i = 0; i < remaining.size(); i++) {
                SellerEntity candidate = remaining.get(i);
                double distance = haversineKm(latitude, longitude, candidate.getLatitude().doubleValue(), candidate.getLongitude().doubleValue());
                if (distance < nearestDistance) { nearestDistance = distance; nearestIndex = i; }
            }
            SellerEntity next = remaining.remove(nearestIndex);
            total += nearestDistance;
            latitude = next.getLatitude().doubleValue();
            longitude = next.getLongitude().doubleValue();
        }
        total += haversineKm(latitude, longitude, first.getDeliveryLatitude().doubleValue(), first.getDeliveryLongitude().doubleValue());
        // Straight-line segments understate road distance; apply a conservative road detour factor.
        return BigDecimal.valueOf(total * 1.25).setScale(2, RoundingMode.HALF_UP);
    }

    private double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 6371.0088 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    void validateSellerDeliveryRadius(SellerEntity seller, Double buyerLatitude, Double buyerLongitude) {
        if (seller == null || !Boolean.TRUE.equals(seller.getLocationVerified())
                || seller.getLatitude() == null || seller.getLongitude() == null
                || buyerLatitude == null || buyerLongitude == null) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Delivery radius cannot be verified for this seller and address. Use store pickup or update verified location details.");
        }
        if (buyerLatitude < -90 || buyerLatitude > 90 || buyerLongitude < -180 || buyerLongitude > 180
                || seller.getLatitude().doubleValue() < -90 || seller.getLatitude().doubleValue() > 90
                || seller.getLongitude().doubleValue() < -180 || seller.getLongitude().doubleValue() > 180) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A valid verified delivery location is required.");
        }
        double lat1 = Math.toRadians(seller.getLatitude().doubleValue());
        double lat2 = Math.toRadians(buyerLatitude);
        double deltaLat = Math.toRadians(buyerLatitude - seller.getLatitude().doubleValue());
        double deltaLon = Math.toRadians(buyerLongitude - seller.getLongitude().doubleValue());
        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2);
        double distanceKm = 6371.0088 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        if (BigDecimal.valueOf(distanceKm).compareTo(deliveryConfigurationService.nearbyRadiusKm()) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Seller is outside the configured delivery radius for this address");
        }
    }

    @Transactional(readOnly = true)
    public Optional<String> confirmedCheckout(UserEntity buyer, String key, boolean grouped) {
        requireBuyer(buyer);
        if (buyer.getUserId() == null || buyer.getUserId().isBlank() || key == null
                || !key.matches("[A-Za-z0-9._:-]{8,100}")) return Optional.empty();
        // V49 records exactly one operation reference. Verify order ownership independently.
        List<String> refs = jdbc.queryForList("""
                SELECT COALESCE(I.ORDER_ID, I.CHECKOUT_GROUP_ID)
                FROM BUYER_CHECKOUT_IDEMPOTENCY I
                WHERE I.BUYER_USER_ID=? AND I.IDEMPOTENCY_KEY=?
                  AND EXISTS (SELECT 1 FROM ORDERS O WHERE O.BUYER_USER_ID=I.BUYER_USER_ID AND
                    ((?=0 AND I.CHECKOUT_GROUP_ID IS NULL AND O.ORDER_ID=I.ORDER_ID AND O.CHECKOUT_GROUP_ID IS NULL)
                     OR (?=1 AND I.ORDER_ID IS NULL AND O.CHECKOUT_GROUP_ID=I.CHECKOUT_GROUP_ID)))
                  AND NOT EXISTS (SELECT 1 FROM ORDERS X WHERE X.CHECKOUT_GROUP_ID=I.CHECKOUT_GROUP_ID
                    AND (X.BUYER_USER_ID IS NULL OR X.BUYER_USER_ID<>I.BUYER_USER_ID))
                """, String.class, buyer.getUserId(), key, grouped ? 1 : 0, grouped ? 1 : 0);
        return refs.size() == 1 ? Optional.ofNullable(refs.get(0)).filter(ref -> !ref.isBlank()) : Optional.empty();
    }

    private Map<String,Object> findPreviousCheckout(String key, String buyerUserId, String hash) {
        if (key == null || key.isBlank()) return null;
        String normalized = key.trim();
        if (!normalized.matches("[A-Za-z0-9._:-]{8,100}"))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Idempotency-Key must contain 8–100 safe characters");
        try {
            Map<String,Object> row = jdbc.queryForMap(
                    "SELECT REQUEST_HASH,ORDER_ID,CHECKOUT_GROUP_ID FROM BUYER_CHECKOUT_IDEMPOTENCY WHERE BUYER_USER_ID=? AND IDEMPOTENCY_KEY=?",
                    buyerUserId, normalized);
            if (!hash.equals(row.get("REQUEST_HASH")))
                throw new ApiException(HttpStatus.CONFLICT, "This idempotency key was already used for a different checkout request");
            return row;
        } catch (org.springframework.dao.EmptyResultDataAccessException ignored) {
            return null;
        }
    }

    private void storeCheckoutRequest(String key, String buyerUserId, String hash, String orderId, String groupId) {
        if (key == null || key.isBlank()) return;
        try {
            jdbc.update("INSERT INTO BUYER_CHECKOUT_IDEMPOTENCY (BUYER_USER_ID,IDEMPOTENCY_KEY,REQUEST_HASH,ORDER_ID,CHECKOUT_GROUP_ID,CREATED_AT) VALUES (?,?,?,?,?,?)",
                    buyerUserId, key.trim(), hash, orderId, groupId, LocalDateTime.now());
        } catch (org.springframework.dao.DuplicateKeyException duplicate) {
            throw new ApiException(HttpStatus.CONFLICT, "A checkout with this idempotency key is already being processed. Retry using the same key.");
        }
    }

    private String requestHash(Object request) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(String.valueOf(request).getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    static BigDecimal catalogPrice(ProductEntity product) {
        BigDecimal unitPrice = product.getEffectivePrice();
        if (unitPrice == null) {
            BigDecimal pct = product.getAdditionalDiscountPercent() == null
                    ? BigDecimal.ZERO : product.getAdditionalDiscountPercent();
            unitPrice = product.getSellerPrice().multiply(BigDecimal.ONE.subtract(
                    pct.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP)))
                    .setScale(2, RoundingMode.HALF_UP);
        }
        return unitPrice;
    }

    public BigDecimal quoteBuyerPlatformFee(int sellerCount) {
        if (sellerCount < 1 || sellerCount > deliveryConfigurationService.maxSellersPerBatch()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid checkout store count");
        }
        BigDecimal fee = orderFinancialSnapshotService.buyerPlatformFee();
        checkFeeScope(fee, sellerCount);
        return fee.multiply(BigDecimal.valueOf(sellerCount));
    }

    private static void checkFeeScope(BigDecimal fee, int sellerCount) {
        if (sellerCount > 1 && fee.signum() != 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Multi-store platform fee policy is not configured");
        }
    }

    private BigDecimal confirmedFee(BigDecimal expected, com.kuraliupdates.bazaar.dto.order.CheckoutQuote quote, int sellerCount) {
        BigDecimal fee = orderFinancialSnapshotService.buyerPlatformFee();
        checkFeeScope(fee, sellerCount);
        BigDecimal total = fee.multiply(BigDecimal.valueOf(sellerCount));
        if (quote == null ? total.signum() != 0 : quote.buyerPlatformFee().compareTo(total) != 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Platform fee changed. Refresh the checkout quote.");
        }
        if (expected == null ? total.signum() != 0 : expected.compareTo(total) != 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Platform fee changed. Reopen checkout to review the new total.");
        }
        return fee;
    }

    private void applyBuyerPlatformFee(OrderEntity order, BigDecimal fee) {
        order.setTotalAmount(order.getTotalAmount().add(fee).setScale(2, RoundingMode.HALF_UP));
        orderRepository.saveAndFlush(order);
        orderFinancialSnapshotService.capture(order, fee);
    }

    private void requireBuyer(UserEntity buyer) {
        if (buyer == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated buyer session is required");
        }
        // The controller has already authorized ROLE_BUYER from the active session.
        // USERS.ROLE is only the account's primary profile and must not override
        // a valid role-scoped session for a multi-profile account.
    }

    /**
     * Serializes checkout eligibility against complaint creation/resolution for this seller.
     * Manual seller approval/status is checked independently above and is never auto-overridden.
     */
    private void enforceComplaintSellerEligibility(String sellerId) {
        List<Map<String,Object>> rows = jdbc.queryForList("SELECT COMPLAINT_SUSPENDED FROM SELLERS WHERE SELLER_ID=? FOR UPDATE", sellerId);
        if (rows.isEmpty() || ((Number) rows.get(0).getOrDefault("COMPLAINT_SUSPENDED", 0)).intValue() == 1) {
            throw new ApiException(HttpStatus.CONFLICT, "This store is temporarily unable to accept new orders while it resolves customer complaints.");
        }
    }

}