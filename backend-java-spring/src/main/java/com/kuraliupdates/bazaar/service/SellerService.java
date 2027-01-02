package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.util.Strings;

import com.kuraliupdates.bazaar.dto.product.ProductResponse;
import com.kuraliupdates.bazaar.dto.order.OrderResponse;
import com.kuraliupdates.bazaar.dto.seller.SellerProductRequest;
import com.kuraliupdates.bazaar.dto.seller.SellerDiscountRequest;
import com.kuraliupdates.bazaar.entity.BillDiscountEntity;
import com.kuraliupdates.bazaar.repository.BillDiscountRepository;
import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.OrderItemEntity;
import com.kuraliupdates.bazaar.entity.ProductEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import com.kuraliupdates.bazaar.repository.ProductRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SellerService {
    private final AuthService authService;
    private final SellerRepository sellerRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final SellerDirectPaymentService sellerDirectPaymentService;
    private final BillDiscountRepository billDiscountRepository;
    private final JdbcTemplate jdbcTemplate;
    private final DeliveryChargeAccountingService deliveryChargeAccountingService;
    private final SellerCreditPolicyService sellerCreditPolicyService;

    @Transactional(readOnly = true)
    public SellerEntity getCurrentSeller(String token) {
        requireSellerSession(token);
        return sellerRepository.findByEmail(authService.requireUser(token).getEmail())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Seller store profile not found"));
    }

    private void requireSellerSession(String token) {
        if (!"SELLER".equalsIgnoreCase(authService.requireSessionRole(token))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "An active seller session is required");
        }
    }

    @Transactional
    public SellerEntity updateStoreAvailability(String token, boolean open) {
        SellerEntity seller = requireApprovedSeller(token);
        seller.setStoreOpen(open);
        return sellerRepository.save(seller);
    }


    @Transactional
    public SellerEntity updateOwnAddress(String token, String address, String locality,
            BigDecimal latitude, BigDecimal longitude) {
        requireSellerSession(token);
        if (address == null || address.isBlank() || address.trim().length() > 500
                || locality == null || locality.isBlank() || locality.trim().length() > 150
                || latitude == null || longitude == null
                || latitude.compareTo(BigDecimal.valueOf(-90)) < 0 || latitude.compareTo(BigDecimal.valueOf(90)) > 0
                || longitude.compareTo(BigDecimal.valueOf(-180)) < 0 || longitude.compareTo(BigDecimal.valueOf(180)) > 0
                || (latitude.compareTo(BigDecimal.ZERO) == 0 && longitude.compareTo(BigDecimal.ZERO) == 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid shop address, locality and map location");
        }
        SellerEntity seller = getCurrentSeller(token);
        boolean changed = !address.trim().equals(seller.getAddress())
                || !locality.trim().equals(seller.getLocality())
                || seller.getLatitude() == null || seller.getLongitude() == null
                || seller.getLatitude().compareTo(latitude) != 0 || seller.getLongitude().compareTo(longitude) != 0;
        if (!changed) return seller;
        seller.setAddress(address.trim());
        seller.setLocality(locality.trim());
        seller.setLatitude(latitude);
        seller.setLongitude(longitude);
        seller.setLocationVerified(false);
        SellerEntity saved = sellerRepository.save(seller);
        var actor = authService.requireUser(token);
        jdbcTemplate.update("INSERT INTO ADMIN_ACCOUNT_AUDIT (AUDIT_ID,ACTOR_USER_ID,ACTOR_EMAIL,TARGET_USER_ID,TARGET_EMAIL,ACTION,PREVIOUS_STATUS,NEW_STATUS,REASON,OCCURRED_AT) VALUES (?,?,?,?,?,?,?,?,?,?)",
                UUID.randomUUID().toString(), actor.getUserId(), actor.getEmail(), seller.getUserId(), seller.getEmail(),
                "SELLER_ADDRESS_CHANGE", seller.getStatus(), seller.getStatus(),
                "Seller changed shop address/locality/map coordinates; location verification reset", LocalDateTime.now());
        return saved;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getProducts(String token) {
        SellerEntity seller = getCurrentSeller(token);
        return productRepository.findBySeller_SellerId(seller.getSellerId()).stream()
                .map(ProductResponse::from).toList();
    }

    @Transactional
    public ProductResponse addProduct(String token, SellerProductRequest request) {
        SellerEntity seller = requireApprovedSeller(token);
        validateProduct(request);
        LocalDateTime now = LocalDateTime.now();
        ProductEntity product = ProductEntity.builder()
                .productId("prod-" + UUID.randomUUID().toString().substring(0, 8))
                .seller(seller)
                .title(request.title().trim())
                .category(request.category().trim())
                .description(Strings.trim(request.description()))
                .imageUrl(Strings.trim(request.imageUrl()))
                .mrp(request.mrp())
                .sellerPrice(request.sellerPrice())
                .taxPriceMode("UNCONFIGURED")
                .additionalDiscountPercent(defaultDiscount(request.additionalDiscountPercent()))
                .stock(request.stock() == null ? 0 : request.stock())
                .unit(blankOr(request.unit(), "1 pc"))
                .tags(request.tags() == null ? null : String.join(",", request.tags()))
                .isFeatured(Boolean.TRUE.equals(request.isFeatured()) ? 1 : 0)
                .createdAt(now)
                .updatedAt(now)
                .build();
        return ProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public ProductResponse updateProduct(String token, String productId, SellerProductRequest request) {
        SellerEntity seller = requireApprovedSeller(token);
        validateProduct(request);
        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        ensureOwnership(product, seller);
        product.setTitle(request.title().trim());
        product.setCategory(request.category().trim());
        product.setDescription(Strings.trim(request.description()));
        product.setImageUrl(Strings.trim(request.imageUrl()));
        product.setMrp(request.mrp());
        product.setSellerPrice(request.sellerPrice());
        product.setAdditionalDiscountPercent(defaultDiscount(request.additionalDiscountPercent()));
        product.setStock(request.stock() == null ? 0 : request.stock());
        product.setUnit(blankOr(request.unit(), "1 pc"));
        product.setTags(request.tags() == null ? null : String.join(",", request.tags()));
        product.setIsFeatured(Boolean.TRUE.equals(request.isFeatured()) ? 1 : 0);
        product.setUpdatedAt(LocalDateTime.now());
        return ProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public void deleteProduct(String token, String productId) {
        SellerEntity seller = requireApprovedSeller(token);
        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        ensureOwnership(product, seller);
        productRepository.delete(product);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrders(String token) {
        SellerEntity seller = getCurrentSeller(token);
        return orderRepository.findBySeller_SellerId(seller.getSellerId()).stream()
                .map(OrderResponse::from)
                .toList();
    }

    @Transactional(noRollbackFor = SellerCreditEnforcementException.class)
    public OrderResponse updateOrderStatus(String token, String orderId, String requestedStatus) {
        SellerEntity seller = requireApprovedSeller(token);
        OrderEntity order = orderRepository.findLockedByOrderId(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.getSeller() == null || !seller.getSellerId().equals(order.getSeller().getSellerId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This order does not belong to your store");
        }

        String current = upper(order.getStatus());
        String next = upper(requestedStatus);
        if (!List.of("ACCEPTED_BY_SELLER", "READY_FOR_PICKUP", "CANCELLED").contains(next)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported seller order status");
        }

        boolean allowed = switch (current) {
            case "PLACED" -> List.of("ACCEPTED_BY_SELLER", "CANCELLED").contains(next);
            case "ACCEPTED_BY_SELLER" -> List.of("READY_FOR_PICKUP", "CANCELLED").contains(next);
            case "PICKED_UP" -> "CANCELLED".equals(next);
            default -> false;
        };
        // Cancellation is an idempotent command. The order row is locked above,
        // so a replay or concurrent retry cannot restore the same stock twice.
        if ("CANCELLED".equals(current) && "CANCELLED".equals(next)) {
            return OrderResponse.from(order);
        }
        if (!allowed) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Order cannot transition from " + current + " to " + next);
        }
        // Credit policy is evaluated only before a new seller acceptance. Existing
        // accepted work and later fulfilment transitions are never interrupted.
        if ("PLACED".equals(current) && "ACCEPTED_BY_SELLER".equals(next)) {
            sellerCreditPolicyService.checkOrderAcceptance(seller.getSellerId(), order.getOrderId());
        }
        // Seller-direct UPI is not considered paid until the seller explicitly confirms
        // the buyer-submitted reference. An unpaid suborder cannot enter dispatch/pickup.
        if ("READY_FOR_PICKUP".equals(next)
                && "UPI".equalsIgnoreCase(order.getPaymentMethod())
                && !"PAID".equalsIgnoreCase(order.getPaymentStatus())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "This seller suborder cannot be dispatched until its UPI payment is confirmed by the seller");
        }

        boolean sellerFaultAfterPickup = "CANCELLED".equals(next) && "PICKED_UP".equals(current);
        if ("CANCELLED".equals(next) && !sellerFaultAfterPickup) {
            if ("PAID".equalsIgnoreCase(order.getPaymentStatus())) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Paid orders require the refund workflow and cannot be cancelled through seller status updates");
            }
            // Before rider pickup the stock is still seller-controlled and can be restored.
            Map<String, Integer> restoreQuantities = new TreeMap<>();
            if (order.getItems() != null) {
                for (OrderItemEntity item : order.getItems()) {
                    if (item.getProduct() == null || item.getProduct().getProductId() == null) {
                        throw new ApiException(HttpStatus.CONFLICT,
                                "Cannot restore inventory because an order item has no product");
                    }
                    restoreQuantities.merge(item.getProduct().getProductId(), item.getQuantity(), Math::addExact);
                }
            }
            for (Map.Entry<String, Integer> entry : restoreQuantities.entrySet()) {
                ProductEntity product = productRepository.findLockedByProductId(entry.getKey())
                        .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT,
                                "Cannot restore inventory because a product no longer exists"));
                int currentStock = product.getStock() == null ? 0 : product.getStock();
                try {
                    product.setStock(Math.addExact(currentStock, entry.getValue()));
                } catch (ArithmeticException overflow) {
                    throw new ApiException(HttpStatus.CONFLICT,
                            "Cannot restore inventory because the stock quantity would overflow");
                }
            }
            sellerDirectPaymentService.cancelUnpaidPaymentForOrder(order.getOrderId());
            if ("UPI".equalsIgnoreCase(order.getPaymentMethod()) && !"PAID".equalsIgnoreCase(order.getPaymentStatus())) {
                order.setPaymentStatus("CANCELLED");
            }
            order.setFulfilmentStatus("CANCELLED");
            // COD has not been collected; retain PENDING_COD.
        }
        if (sellerFaultAfterPickup) {
            // A seller cancellation after the rider's recorded pickup is the
            // trusted system event that classifies this as seller-caused failure.
            // Do not put picked-up inventory back into sellable stock.
            order.setFulfilmentStatus("SELLER_FAULT_CANCELLED_AFTER_PICKUP");
        }

        order.setStatus(next);
        order.setUpdatedAt(LocalDateTime.now());
        OrderEntity saved = orderRepository.save(order);
        if (sellerFaultAfterPickup) {
            LocalDateTime occurredAt = LocalDateTime.now();
            sellerDirectPaymentService.requestFullRefundForSellerFault(order.getOrderId(), seller.getUserId());
            List<OrderEntity> sellerCheckoutOrders = order.getCheckoutGroupId() == null
                    ? List.of(order)
                    : orderRepository.findByCheckoutGroupIdOrderByPlacedAtAsc(order.getCheckoutGroupId());
            deliveryChargeAccountingService.accrueSellerRiderPayoutLiabilityAfterSellerFault(
                    order, sellerCheckoutOrders, occurredAt);

            String routeId = null;
            try {
                routeId = jdbcTemplate.queryForObject(
                        "SELECT ROUTE_ID FROM DELIVERY_ROUTE_ORDERS WHERE ORDER_ID=? FETCH FIRST 1 ROW ONLY",
                        String.class, order.getOrderId());
            } catch (org.springframework.dao.EmptyResultDataAccessException ignored) {
                // Historical/legacy deliveries may not have a persisted route projection.
            }
            if (routeId != null) {
                jdbcTemplate.update("""
                    UPDATE DELIVERY_ROUTE_STOPS
                       SET STATUS='SKIPPED',COMPLETED_AT=CURRENT_TIMESTAMP
                     WHERE ROUTE_ID=? AND ORDER_ID=? AND STOP_TYPE='BUYER_DROPOFF'
                    """, routeId, order.getOrderId());
                jdbcTemplate.update("""
                    UPDATE DELIVERY_ROUTES
                       SET UPDATED_AT=CURRENT_TIMESTAMP,ROUTE_REVISION=ROUTE_REVISION+1
                     WHERE ROUTE_ID=?
                    """, routeId);
            }
            if (routeId != null && order.getDeliveryAgent() != null) {
                List<String> routeOrderIds = jdbcTemplate.queryForList(
                        "SELECT ORDER_ID FROM DELIVERY_ROUTE_ORDERS WHERE ROUTE_ID=? ORDER BY ADDED_AT,ORDER_ID",
                        String.class, routeId);
                List<OrderEntity> routeOrders = orderRepository.findAllById(routeOrderIds);
                deliveryChargeAccountingService.accrueRoutePayoutAndCreditAgent(
                        routeOrders, order.getDeliveryAgent().getAgentId(), routeId, occurredAt);
                jdbcTemplate.update("""
                    UPDATE DELIVERY_ROUTES SET STATUS='COMPLETED',COMPLETED_AT=CURRENT_TIMESTAMP,
                           UPDATED_AT=CURRENT_TIMESTAMP
                     WHERE ROUTE_ID=? AND NOT EXISTS (
                         SELECT 1 FROM DELIVERY_ROUTE_ORDERS R JOIN ORDERS O ON O.ORDER_ID=R.ORDER_ID
                          WHERE R.ROUTE_ID=? AND NOT (
                              O.STATUS='DELIVERED' OR
                              (O.STATUS='CANCELLED' AND O.FULFILMENT_STATUS='SELLER_FAULT_CANCELLED_AFTER_PICKUP')
                          )
                     )
                    """, routeId, routeId);
            }
        }
        // Materialize the response while this transaction is still open. OrderResponse
        // reads lazy order items and related entities.
        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<BillDiscountEntity> getDiscounts(String token) {
        SellerEntity seller = getCurrentSeller(token);
        return billDiscountRepository.findBySeller_SellerIdOrderByMinBillAmountAsc(seller.getSellerId());
    }

    @Transactional
    public BillDiscountEntity addDiscount(String token, SellerDiscountRequest request) {
        SellerEntity seller = requireApprovedSeller(token);
        if ((request.discountPercentage() == null) == (request.flatDiscount() == null)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Provide either percentage or flat discount");
        }
        if (request.discountPercentage() != null && request.discountPercentage().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Discount percentage cannot exceed 100%");
        }
        return billDiscountRepository.save(BillDiscountEntity.builder()
                .ruleId("disc-" + UUID.randomUUID().toString().substring(0, 8))
                .seller(seller).minBillAmount(request.minBillAmount())
                .discountPercentage(request.discountPercentage()).flatDiscount(request.flatDiscount())
                .description(request.description().trim()).createdAt(LocalDateTime.now()).build());
    }

    @Transactional
    public void deleteDiscount(String token, String ruleId) {
        SellerEntity seller = requireApprovedSeller(token);
        BillDiscountEntity rule = billDiscountRepository.findById(ruleId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Discount rule not found"));
        if (rule.getSeller() == null || !seller.getSellerId().equals(rule.getSeller().getSellerId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This discount does not belong to your store");
        }
        billDiscountRepository.delete(rule);
    }

    private SellerEntity requireApprovedSeller(String token) {
        SellerEntity seller = getCurrentSeller(token);
        if (!"APPROVED".equalsIgnoreCase(seller.getStatus())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Your store is not approved yet. Current status: " + seller.getStatus());
        }
        return seller;
    }

    private void ensureOwnership(ProductEntity product, SellerEntity seller) {
        if (product.getSeller() == null || !seller.getSellerId().equals(product.getSeller().getSellerId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This product does not belong to your store");
        }
    }

    private void validateProduct(SellerProductRequest request) {
        // Match the effective Oracle column bounds, including internal DTO callers.
        validateText("Product title", Strings.trim(request.title()), 255, true);
        validateText("Product category", Strings.trim(request.category()), 100, true);
        validateText("Product image URL", Strings.trim(request.imageUrl()), 500, false);
        validateText("Product unit", blankOr(request.unit(), "1 pc"), 50, false);
        validateText("Combined product tags", request.tags() == null ? null : String.join(",", request.tags()), 500, false);
        validateDecimal("MRP", request.mrp(), new BigDecimal("99999999.99"), false);
        validateDecimal("Seller price", request.sellerPrice(), new BigDecimal("99999999.99"), false);
        validateDecimal("Additional discount", defaultDiscount(request.additionalDiscountPercent()), BigDecimal.valueOf(100), true);
        if (request.stock() != null && request.stock() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Stock must not be negative");
        }

        if (request.sellerPrice().compareTo(request.mrp()) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Seller price cannot be higher than MRP");
        }
    }

    private void validateText(String label, String value, int maximum, boolean required) {
        if (required && (value == null || value.isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, label + " is required");
        }
        if (value != null && value.length() > maximum) {
            throw new ApiException(HttpStatus.BAD_REQUEST, label + " cannot exceed " + maximum + " characters");
        }
    }

    private void validateDecimal(String label, BigDecimal value, BigDecimal maximum, boolean zeroAllowed) {
        BigDecimal minimum = zeroAllowed ? BigDecimal.ZERO : new BigDecimal("0.01");
        if (value == null || value.compareTo(minimum) < 0 || value.compareTo(maximum) > 0
                || value.stripTrailingZeros().scale() > 2) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    label + " must be between " + minimum.toPlainString() + " and " + maximum.toPlainString()
                            + " with at most two decimal places");
        }
    }

    private BigDecimal defaultDiscount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }


    private String blankOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase();
    }
}
