package com.kuraliupdates.bazaar.dto.order;

import com.kuraliupdates.bazaar.exception.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Informational breakdown. Client-supplied prices never determine a charge. */
public record CheckoutQuote(@NotNull BigDecimal subtotal, @NotNull BigDecimal deliveryFee,
                            @NotNull BigDecimal buyerPlatformFee, @NotNull BigDecimal totalAmount,
                            @NotEmpty Map<String, @NotNull BigDecimal> sellerTotals,
                            @NotEmpty Map<String, @NotNull BigDecimal> itemTotals) {
    public record Request(@NotEmpty List<@Valid @NotNull OrderItemRequest> items,
                          @NotNull @Pattern(regexp="DELIVERY|STORE_PICKUP") String fulfilmentMode,
                          @DecimalMin("-90") @DecimalMax("90") Double deliveryLatitude,
                          @DecimalMin("-180") @DecimalMax("180") Double deliveryLongitude) {}

    /** Compare the independently priced response before the transaction commits. */
    public void verify(List<OrderPlacementResponse> placements) {
        BigDecimal products = BigDecimal.ZERO;
        BigDecimal delivery = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        int lines = 0;
        if (placements.size() != sellerTotals.size()) throw changed();
        for (var placement : placements) {
            var order = placement.order();
            compare(sellerTotals.get(order.sellerId()), order.totalAmount());
            products = products.add(order.subtotal());
            delivery = delivery.add(order.deliveryFee());
            total = total.add(order.totalAmount());
            for (var item : order.items()) {
                compare(itemTotals.get(item.productId()), item.totalPrice());
                lines++;
            }
        }
        if (lines != itemTotals.size()) throw changed();
        compare(subtotal, products);
        compare(deliveryFee, delivery);
        compare(totalAmount, total);
    }

    private static void compare(BigDecimal expected, BigDecimal actual) {
        if (expected == null || actual == null || expected.compareTo(actual) != 0) throw changed();
    }

    private static ApiException changed() {
        return new ApiException(HttpStatus.CONFLICT, "Checkout prices changed. Refresh the quote and review the new total.");
    }
}
