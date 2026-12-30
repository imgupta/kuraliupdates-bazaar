package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.order.CheckoutQuote;
import com.kuraliupdates.bazaar.dto.order.OrderItemRequest;
import com.kuraliupdates.bazaar.entity.*;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Prices a cart without reserving stock, closing offers, creating payments or issuing OTPs. */
@Service
@RequiredArgsConstructor
public class CheckoutQuoteService {
    private final ProductRepository products;
    private final OrderService orders;
    private final DeliveryConfigurationService delivery;
    private final GoogleRoutesService routes;
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public CheckoutQuote preview(CheckoutQuote.Request request, UserEntity buyer) {
        boolean pickup = "STORE_PICKUP".equals(request.fulfilmentMode());
        if (pickup && !delivery.isStorePickupEnabled()) throw conflict("Store pickup is currently disabled");
        Map<String,OrderEntity> groups = new TreeMap<>();
        Map<String,BigDecimal> lines = new TreeMap<>();
        for (OrderItemRequest item : request.items()) {
            String id = item.productId().trim();
            if (lines.containsKey(id)) throw conflict("Combine duplicate product lines before checkout");
            ProductEntity product = products.findById(id).orElseThrow(() -> conflict("Product no longer available"));
            SellerEntity seller = product.getSeller();
            if (seller == null || !"APPROVED".equalsIgnoreCase(seller.getStatus())
                    || Boolean.FALSE.equals(seller.getStoreOpen()) || product.getStock() == null
                    || product.getStock() < item.quantity()) throw conflict("Store or product unavailable");
            OrderEntity group = groups.computeIfAbsent(seller.getSellerId(), ignored -> {
                if (!pickup) orders.validateSellerDeliveryRadius(seller, request.deliveryLatitude(), request.deliveryLongitude());
                return OrderEntity.builder().seller(seller).subtotal(BigDecimal.ZERO)
                        .deliveryLatitude(pickup ? null : BigDecimal.valueOf(request.deliveryLatitude()))
                        .deliveryLongitude(pickup ? null : BigDecimal.valueOf(request.deliveryLongitude())).build();
            });
            BigDecimal value = price(product, item, buyer).multiply(BigDecimal.valueOf(item.quantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            lines.put(id, value);
            group.setSubtotal(group.getSubtotal().add(value));
        }
        BigDecimal fees = orders.quoteBuyerPlatformFee(groups.size());
        BigDecimal perOrder = fees.divide(BigDecimal.valueOf(groups.size()));
        BigDecimal subtotal = lines.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal charge = pickup ? BigDecimal.ZERO : tariff(List.copyOf(groups.values()));
        BigDecimal remaining = charge;
        BigDecimal payableDelivery = BigDecimal.ZERO;
        Map<String,BigDecimal> totals = new TreeMap<>();
        for (var entry : groups.entrySet()) {
            OrderEntity order = entry.getValue();
            BigDecimal share = totals.size() + 1 == groups.size() ? remaining
                    : charge.multiply(order.getSubtotal()).divide(subtotal, 2, RoundingMode.HALF_UP);
            if (share.signum() < 0) throw conflict("Delivery allocation requires review");
            remaining = remaining.subtract(share);
            BigDecimal threshold = order.getSeller().getMinOrderForFreeDelivery();
            if (threshold == null) threshold = BigDecimal.valueOf(499); // OrderService's existing seller default
            BigDecimal buyerCharge = order.getSubtotal().compareTo(threshold) >= 0 ? BigDecimal.ZERO : share;
            payableDelivery = payableDelivery.add(buyerCharge);
            totals.put(entry.getKey(), order.getSubtotal().add(buyerCharge).add(perOrder));
        }
        return new CheckoutQuote(subtotal, payableDelivery, fees, subtotal.add(payableDelivery).add(fees), totals, lines);
    }

    private BigDecimal tariff(List<OrderEntity> groups) {
        BigDecimal km = routes.calculateCombinedRouteKm(groups);
        if (km == null) km = orders.approximateCombinedRouteKm(groups);
        if (km == null || km.signum() < 0 || (groups.size() > 1 && km.compareTo(delivery.maxRouteKm()) > 0))
            throw conflict("Delivery route unavailable. Check the address or choose pickup.");
        return delivery.customerBaseFee().add(km.multiply(delivery.customerPerKmFee())).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal price(ProductEntity product, OrderItemRequest item, UserEntity buyer) {
        BigDecimal price = OrderService.catalogPrice(product);
        if (item.acceptedOfferId() != null && !item.acceptedOfferId().isBlank()) {
            price = jdbc.query("""
                    SELECT m.OFFER_PRICE FROM CHAT_MESSAGES m JOIN NEGOTIATION_CHATS c ON c.CHAT_ID=m.CHAT_ID
                    WHERE m.MESSAGE_ID=? AND m.OFFER_STATUS='ACCEPTED' AND c.PRODUCT_ID=? AND c.SELLER_ID=?
                      AND LOWER(c.BUYER_EMAIL)=? AND c.CURRENT_AGREED_PRICE=m.OFFER_PRICE
                      AND c.BARGAIN_STATUS='ACCEPTED' AND c.EXPIRES_AT IS NULL
                    """, rs -> rs.next() ? rs.getBigDecimal(1) : null, item.acceptedOfferId().trim(),
                    product.getProductId(), product.getSeller().getSellerId(),
                    buyer.getEmail() == null ? "" : OrderBuyerAccessPolicy.normalizedEmail(buyer.getEmail()));
            if (price == null || (item.negotiatedPrice() != null && price.compareTo(item.negotiatedPrice()) != 0))
                throw conflict("The accepted price changed. Review the offer.");
        } else if (item.negotiatedPrice() != null) {
            throw conflict("Missing accepted offer reference");
        }
        if (price == null || price.signum() <= 0) throw conflict("Product price unavailable");
        return price;
    }

    private ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }
}
