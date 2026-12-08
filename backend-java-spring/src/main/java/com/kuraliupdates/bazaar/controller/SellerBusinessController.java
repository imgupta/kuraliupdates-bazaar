package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.dto.seller.SellerProductRequest;
import com.kuraliupdates.bazaar.dto.product.ProductResponse;
import com.kuraliupdates.bazaar.service.SellerService;
import com.kuraliupdates.bazaar.service.SellerCommercialReadService;
import com.kuraliupdates.bazaar.service.SellerPurchaseInvoiceDirectoryService;
import com.kuraliupdates.bazaar.service.SellerPurchaseInvoiceReadService;
import com.kuraliupdates.bazaar.service.SellerPurchaseInvoiceReviewService;
import com.kuraliupdates.bazaar.service.SellerPurchaseInvoiceInventoryService;
import com.kuraliupdates.bazaar.service.SellerPurchaseInvoiceIngestionService;
import org.springframework.transaction.annotation.Transactional;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.service.AuthService;
import com.kuraliupdates.bazaar.service.SellerInvoiceOcrService;
import com.kuraliupdates.bazaar.service.SellerInvoiceLineParser;
import com.kuraliupdates.bazaar.service.SellerSubscriptionBillingService;
import com.kuraliupdates.bazaar.service.MalwareScanner;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@RestController
@RequiredArgsConstructor
public class SellerBusinessController {
    private final AuthService authService;
    private final SellerRepository sellers;
    private final JdbcTemplate jdbc;
    private final SellerInvoiceOcrService ocr;
    private final SellerInvoiceLineParser invoiceLineParser;
    private final SellerSubscriptionBillingService subscriptionBilling;
    private final MalwareScanner malwareScanner;
    private final SellerService sellerService;
    private final SellerCommercialReadService commercialReadService;
    private final SellerPurchaseInvoiceDirectoryService purchaseInvoiceDirectoryService;
    private final SellerPurchaseInvoiceReadService purchaseInvoiceReadService;
    private final SellerPurchaseInvoiceReviewService purchaseInvoiceReviewService;
    private final SellerPurchaseInvoiceInventoryService purchaseInvoiceInventoryService;
    private final SellerPurchaseInvoiceIngestionService purchaseInvoiceIngestionService;

    @PostMapping(value = "/sellers/me/purchase-invoices", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<Map<String, Object>> uploadInvoice(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam("file") MultipartFile file) throws IOException {
        SellerEntity seller = currentSeller(authorization);
        Map<String, Object> response = purchaseInvoiceIngestionService.upload(seller,
                file.getOriginalFilename(), file.getContentType(), file.getSize(), file.getBytes());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/sellers/me/purchase-invoices")
    public List<Map<String, Object>> listInvoices(@RequestHeader(value = "Authorization", required = false) String authorization) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceDirectoryService.listNeedsReview(seller.getSellerId());
    }

    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/retry-ocr")
    @Transactional
    public Map<String, Object> retryInvoiceOcr(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable String invoiceId) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceIngestionService.retryOcr(invoiceId, seller.getSellerId());
    }

    @GetMapping("/sellers/me/purchase-invoices/{invoiceId}")
    public Map<String,Object> getInvoice(@RequestHeader(value="Authorization", required=false) String authorization,@PathVariable String invoiceId) {
        SellerEntity seller=currentSeller(authorization);
        return invoice(invoiceId,seller.getSellerId());
    }


    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/items")
    public Map<String, Object> addManualItem(@RequestHeader(value = "Authorization", required = false) String authorization,
                                             @PathVariable String invoiceId, @RequestBody ManualItem request) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceReviewService.addManualItem(invoiceId, seller.getSellerId(),
                request == null ? null : request.name(), request == null ? null : request.quantity(),
                request == null ? null : request.unit(), request == null ? null : request.purchaseCost());
    }

    @PutMapping("/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}")
    public Map<String, Object> reviewItem(@RequestHeader(value = "Authorization", required = false) String authorization,
                                          @PathVariable String invoiceId, @PathVariable String itemId,
                                          @RequestBody ReviewItem request) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceReviewService.reviewItem(invoiceId, seller.getSellerId(), itemId,
                request == null ? null : request.quantity(), request == null ? null : request.mrp(),
                request == null ? null : request.sellerPrice());
    }

    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}/skip")
    public Map<String, Object> skipItem(@RequestHeader(value = "Authorization", required = false) String authorization,
                                        @PathVariable String invoiceId, @PathVariable String itemId) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceReviewService.skipItem(invoiceId, seller.getSellerId(), itemId);
    }

    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/post-to-inventory")
    @Transactional
    public Map<String, Object> postToInventory(@RequestHeader(value = "Authorization", required = false) String authorization,
                                               @PathVariable String invoiceId) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceInventoryService.postToInventory(authorization, seller, invoiceId);
    }

    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/complete-review")
    public Map<String, Object> completeReview(@RequestHeader(value = "Authorization", required = false) String authorization,
                                              @PathVariable String invoiceId) {
        SellerEntity seller = currentSeller(authorization);
        return purchaseInvoiceReviewService.completeReview(invoiceId, seller.getSellerId());
    }

    @GetMapping("/sellers/me/commercial-terms")
    public Map<String, Object> commercialTerms(@RequestHeader(value = "Authorization", required = false) String authorization) {
        SellerEntity seller = currentSeller(authorization);
        return commercialReadService.commercialTerms(seller.getSellerId());
    }

    @GetMapping("/sellers/me/subscription-invoices")
    public List<Map<String,Object>> subscriptionInvoices(
            @RequestHeader(value="Authorization", required=false) String authorization) {
        SellerEntity seller=currentSeller(authorization);
        return subscriptionBilling.invoices(seller.getSellerId());
    }

    @GetMapping("/sellers/me/commission-ledger")
    public List<Map<String, Object>> commissionLedger(@RequestHeader(value = "Authorization", required = false) String authorization) {
        SellerEntity seller = currentSeller(authorization);
        return commercialReadService.commissionLedger(seller.getSellerId());
    }

    private boolean configEnabled(String key, boolean fallback) {
        try { return "true".equalsIgnoreCase(Objects.toString(jdbc.queryForObject("SELECT CONFIG_VALUE FROM KU_COMPLIANCE_CONFIG WHERE CONFIG_KEY=?", String.class, key), Boolean.toString(fallback))); }
        catch (org.springframework.dao.EmptyResultDataAccessException ex) { return fallback; }
    }

    private SellerEntity currentSeller(String authorization) {
        String token=authorization!=null && authorization.startsWith("Bearer ")?authorization.substring(7).trim():null;
        UserEntity user=authService.requireUser(token);
        if(!"SELLER".equalsIgnoreCase(authService.requireSessionRole(token))) throw new ApiException(HttpStatus.FORBIDDEN,"An active seller session is required");
        return sellers.findByUserId(user.getUserId()).orElseThrow(()->new ApiException(HttpStatus.FORBIDDEN,"Seller profile required"));
    }
    private Map<String, Object> invoice(String id, String sellerId) {
        return purchaseInvoiceReadService.invoice(id, sellerId);
    }

    private void insertDraftLines(String invoiceId,String text) {
        SellerInvoiceLineParser.ParseResult parsed = invoiceLineParser.parse(text);
        int line=0;
        for (SellerInvoiceLineParser.Candidate candidate : parsed.lines()) {
            line++;
            jdbc.update("INSERT INTO SELLER_PURCHASE_INVOICE_ITEMS (ITEM_ID,INVOICE_ID,LINE_NUMBER,EXTRACTED_NAME,EXTRACTED_QUANTITY,UNIT,PURCHASE_UNIT_COST,CONFIDENCE,REVIEW_STATUS,CREATED_AT,UPDATED_AT) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                    "invi-"+UUID.randomUUID(),invoiceId,line,candidate.name(),candidate.quantity(),candidate.unit(),candidate.unitCost(),candidate.confidence(),"PENDING",LocalDateTime.now(),LocalDateTime.now());
        }
    }

    private String sha256(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException("SHA-256 is unavailable", impossible); }
    }
    private boolean validSignature(String mime,byte[] b) {
        if(mime.equals("image/jpeg")) return b.length>3 && (b[0]&255)==255 && (b[1]&255)==216;
        if(mime.equals("image/png")) return b.length>8 && (b[0]&255)==137 && b[1]==80 && b[2]==78 && b[3]==71;
        return b.length>4 && b[0]=='%' && b[1]=='P' && b[2]=='D' && b[3]=='F';
    }
    public record ReviewItem(BigDecimal quantity,BigDecimal mrp,BigDecimal sellerPrice) {}
    public record ManualItem(String name,BigDecimal quantity,String unit,BigDecimal purchaseCost) {}
}
