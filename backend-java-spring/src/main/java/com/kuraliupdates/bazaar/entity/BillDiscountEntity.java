package com.kuraliupdates.bazaar.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "BILL_DISCOUNTS")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillDiscountEntity {

    @Id
    @Column(name = "RULE_ID", length = 64)
    @io.swagger.v3.oas.annotations.media.Schema(description = "Discount rule identifier in the bill discount response") private String ruleId;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "SELLER_ID", nullable = false)
    @io.swagger.v3.oas.annotations.media.Schema(description = "seller in the bill discount response") private SellerEntity seller;

    @Column(name = "MIN_BILL_AMOUNT", nullable = false, precision = 10, scale = 2)
    @io.swagger.v3.oas.annotations.media.Schema(description = "min bill amount in the bill discount response") private BigDecimal minBillAmount;

    @Column(name = "DISCOUNT_PCT", precision = 5, scale = 2)
    @io.swagger.v3.oas.annotations.media.Schema(description = "discount percentage in the bill discount response") private BigDecimal discountPercentage;

    @Column(name = "FLAT_DISCOUNT", precision = 10, scale = 2)
    @io.swagger.v3.oas.annotations.media.Schema(description = "flat discount in the bill discount response") private BigDecimal flatDiscount;

    @Column(name = "DESCRIPTION", nullable = false)
    @io.swagger.v3.oas.annotations.media.Schema(description = "description in the bill discount response") private String description;

    @Column(name = "CREATED_AT")
    @io.swagger.v3.oas.annotations.media.Schema(description = "Creation timestamp in the bill discount response") private LocalDateTime createdAt;
}
