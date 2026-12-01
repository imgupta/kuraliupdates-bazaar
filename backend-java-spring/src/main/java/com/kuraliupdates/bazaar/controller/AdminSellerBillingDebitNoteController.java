package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerBillingDebitNoteService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class AdminSellerBillingDebitNoteController {
    private final SellerBillingDebitNoteService debitNotes;

    @PostMapping("/admin/seller-billing/invoices/{invoiceId}/debit-notes")
    public Map<String,Object> issue(@PathVariable String invoiceId,
            @Valid @RequestBody DebitNoteRequest request, Authentication actor) {
        if (actor == null || !actor.isAuthenticated()
                || actor.getAuthorities().stream().noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrator access is required");
        }
        return debitNotes.issue(invoiceId, request.amount(), request.reason(),
                request.idempotencyKey(), actor.getName());
    }

    public record DebitNoteRequest(
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,
            @NotBlank @Size(max = 500) String reason,
            @NotBlank @Size(min = 16, max = 100) String idempotencyKey) { }
}
