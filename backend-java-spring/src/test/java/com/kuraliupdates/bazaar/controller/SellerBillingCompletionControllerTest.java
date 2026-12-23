package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SellerBillingCompletionControllerTest {
    private final AuthService auth = mock(AuthService.class);
    private final SellerRepository sellers = mock(SellerRepository.class);
    private final SellerBillingInstructionsService instructions = mock(SellerBillingInstructionsService.class);
    private final SellerPrepaidTopupReviewService review = mock(SellerPrepaidTopupReviewService.class);
    private final SellerPrepaidAdjustmentService adjustments = mock(SellerPrepaidAdjustmentService.class);
    private final SellerPrepaidTopupProofService proofs = mock(SellerPrepaidTopupProofService.class);
    private final SellerBillingCreditNoteService creditNotes = mock(SellerBillingCreditNoteService.class);
    private final SellerBillingCompletionController controller = new SellerBillingCompletionController(
            auth, sellers, instructions, review, adjustments, proofs, creditNotes);

    private UsernamePasswordAuthenticationToken admin() {
        UserEntity user = UserEntity.builder().userId("admin-42").email("admin@example.test").role("ADMIN").build();
        return new UsernamePasswordAuthenticationToken(user, "session",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    private void sellerSession() {
        when(auth.requireUser("seller-session")).thenReturn(
                UserEntity.builder().userId("seller-user-1").role("SELLER").build());
        when(auth.requireSessionRole("seller-session")).thenReturn("SELLER");
        when(sellers.findByUserId("seller-user-1")).thenReturn(Optional.of(
                SellerEntity.builder().sellerId("seller-1").build()));
    }

    @Test
    void sellerReadsInstructionsAndUploadsProofWithinResolvedSellerScope() {
        sellerSession();
        List<Map<String,Object>> expected = List.of(Map.of("method", "UPI"));
        when(instructions.activeInstructions()).thenReturn(expected);
        Map<String,Object> uploaded = Map.of("topupId", "topup-1", "status", "SUBMITTED");
        when(proofs.upload("topup-1", "seller-1", "receipt.png", "image/png", "base64"))
                .thenReturn(uploaded);

        assertSame(expected, controller.sellerInstructions("Bearer seller-session"));
        assertSame(uploaded, controller.uploadProof("Bearer seller-session", "topup-1",
                new SellerBillingCompletionController.ProofRequest("receipt.png", "image/png", "base64")));
        verify(proofs).upload("topup-1", "seller-1", "receipt.png", "image/png", "base64");
    }

    @Test
    void sellerCannotUseBillingRoutesWithBuyerRoleOrMissingSellerProfile() {
        when(auth.requireUser("buyer-session")).thenReturn(
                UserEntity.builder().userId("buyer-1").role("BUYER").build());
        when(auth.requireSessionRole("buyer-session")).thenReturn("BUYER");

        ApiException wrongRole = assertThrows(ApiException.class,
                () -> controller.sellerInstructions("Bearer buyer-session"));
        assertEquals(HttpStatus.FORBIDDEN, wrongRole.getStatus());

        when(auth.requireSessionRole("seller-session")).thenReturn("SELLER");
        when(auth.requireUser("seller-session")).thenReturn(
                UserEntity.builder().userId("seller-user-1").role("SELLER").build());
        when(sellers.findByUserId("seller-user-1")).thenReturn(Optional.empty());
        ApiException missingProfile = assertThrows(ApiException.class,
                () -> controller.resubmit("Bearer seller-session", "topup-1",
                        new SellerBillingCompletionController.NoteRequest("Updated reference")));
        assertEquals(HttpStatus.FORBIDDEN, missingProfile.getStatus());
        verifyNoInteractions(instructions, proofs, review);
    }

    @Test
    void adminMutationsPersistStableAuthenticatedUserIdRatherThanPrincipalToString() {
        var actor = admin();
        var instruction = new SellerBillingCompletionController.InstructionRequest(
                "UPI", "UPI transfer", "Kurali Updates", "kurali@upi",
                null, null, null, "Pay by UPI", true);
        Map<String,Object> saved = Map.of("success", true);
        when(instructions.save("UPI", "UPI transfer", "Kurali Updates", "kurali@upi",
                null, null, null, "Pay by UPI", true, "admin-42")).thenReturn(saved);
        when(review.requestInfo("topup-1", "Need clearer receipt", "admin-42")).thenReturn(saved);
        when(adjustments.create("seller-1", "CREDIT", new BigDecimal("25.00"),
                "Correction", "admin-42")).thenReturn(saved);
        when(creditNotes.issue("invoice-1", new BigDecimal("25.00"), "Correction",
                "idem-12345678", "admin-42")).thenReturn(saved);

        assertSame(saved, controller.saveInstructions(instruction, actor));
        assertSame(saved, controller.requestInfo("topup-1",
                new SellerBillingCompletionController.NoteRequest("Need clearer receipt"), actor));
        assertSame(saved, controller.adjustment("seller-1",
                new SellerBillingCompletionController.AdjustmentRequest("CREDIT",
                        new BigDecimal("25.00"), "Correction"), actor));
        assertSame(saved, controller.creditNote("invoice-1",
                new SellerBillingCompletionController.CreditNoteRequest(
                        new BigDecimal("25.00"), "Correction", "idem-12345678"), actor));

        verify(instructions).save("UPI", "UPI transfer", "Kurali Updates", "kurali@upi",
                null, null, null, "Pay by UPI", true, "admin-42");
        verify(review).requestInfo("topup-1", "Need clearer receipt", "admin-42");
        verify(adjustments).create("seller-1", "CREDIT", new BigDecimal("25.00"),
                "Correction", "admin-42");
        verify(creditNotes).issue("invoice-1", new BigDecimal("25.00"), "Correction",
                "idem-12345678", "admin-42");
    }

    @Test
    void adminBillingWritesRejectMalformedPrincipalAndNonAdminBeforeServiceCalls() {
        var malformed = new UsernamePasswordAuthenticationToken("admin@example.test", "session",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        ApiException identity = assertThrows(ApiException.class, () -> controller.requestInfo(
                "topup-1", new SellerBillingCompletionController.NoteRequest("Review"), malformed));
        assertEquals(HttpStatus.UNAUTHORIZED, identity.getStatus());

        var seller = new UsernamePasswordAuthenticationToken("seller", "session",
                List.of(new SimpleGrantedAuthority("ROLE_SELLER")));
        ApiException role = assertThrows(ApiException.class, () -> controller.requestInfo(
                "topup-1", new SellerBillingCompletionController.NoteRequest("Review"), seller));
        assertEquals(HttpStatus.FORBIDDEN, role.getStatus());
        verifyNoInteractions(instructions, review, adjustments, creditNotes);
    }
}
