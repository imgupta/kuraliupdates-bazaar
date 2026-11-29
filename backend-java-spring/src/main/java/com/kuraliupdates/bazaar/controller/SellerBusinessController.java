package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.dto.seller.SellerProductRequest;
import com.kuraliupdates.bazaar.dto.product.ProductResponse;
import com.kuraliupdates.bazaar.service.SellerService;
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
    private static final long MAX_INVOICE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> MIME_TYPES = Set.of("image/jpeg", "image/png", "application/pdf");
    private final AuthService authService;
    private final SellerRepository sellers;
    private final JdbcTemplate jdbc;
    private final SellerInvoiceOcrService ocr;
    private final SellerInvoiceLineParser invoiceLineParser;
    private final SellerSubscriptionBillingService subscriptionBilling;
    private final MalwareScanner malwareScanner;
    private final SellerService sellerService;

    @PostMapping(value="/sellers/me/purchase-invoices", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public ResponseEntity<Map<String,Object>> uploadInvoice(
            @RequestHeader(value="Authorization", required=false) String authorization,
            @RequestParam("file") MultipartFile file) throws IOException {
        SellerEntity seller = currentSeller(authorization);
        if (!"APPROVED".equalsIgnoreCase(seller.getStatus()))
            throw new ApiException(HttpStatus.FORBIDDEN, "Your shop must be approved before adding inventory");
        String mime = Optional.ofNullable(file.getContentType()).orElse("").toLowerCase(Locale.ROOT);
        if (file.isEmpty() || file.getSize() > MAX_INVOICE_BYTES || !MIME_TYPES.contains(mime))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Upload a JPG, PNG or PDF purchase bill up to 5 MB");
        byte[] bytes = file.getBytes();
        if (!validSignature(mime, bytes)) throw new ApiException(HttpStatus.BAD_REQUEST, "The file content does not match its file type");
        String malwareStatus = "NOT_SCANNED";
        LocalDateTime malwareScannedAt = null;
        if (configEnabled("SELLER_BILL_MALWARE_SCAN_ENABLED", true)) {
            try {
                if (malwareScanner.scan(bytes) != MalwareScanner.ScanResult.CLEAN)
                    throw new ApiException(HttpStatus.BAD_REQUEST, "This purchase bill was blocked by the malware scanner");
                malwareStatus = "CLEAN";
                malwareScannedAt = LocalDateTime.now();
            } catch (IllegalStateException unavailable) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Purchase bill upload is temporarily unavailable because malware scanning is not configured or reachable");
            }
        }
        String hash = sha256(bytes);
        String invoiceId = "inv-" + UUID.randomUUID();
        String name = Optional.ofNullable(file.getOriginalFilename()).orElse("purchase-bill").replaceAll("[^A-Za-z0-9._-]", "_");
        String extracted = mime.equals("application/pdf") ? ocr.extractPdfText(bytes) : ocr.extractText(bytes);
        SellerInvoiceLineParser.ParseResult parsed = invoiceLineParser.parse(extracted);
        String ocrStatus = parsed.lines().isEmpty() ? "MANUAL_REVIEW" : "EXTRACTED";
        try {
            List<String> previousDrafts = jdbc.queryForList("SELECT INVOICE_ID FROM SELLER_PURCHASE_INVOICES WHERE SELLER_ID=? AND INVOICE_STATUS='NEEDS_REVIEW' FOR UPDATE", String.class, seller.getSellerId());
            for (String previousId : previousDrafts) {
                jdbc.update("DELETE FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=?", previousId);
                jdbc.update("DELETE FROM SELLER_PURCHASE_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=? AND INVOICE_STATUS='NEEDS_REVIEW'", previousId, seller.getSellerId());
            }
            jdbc.update("INSERT INTO SELLER_PURCHASE_INVOICES (INVOICE_ID,SELLER_ID,FILE_NAME,CONTENT_TYPE,FILE_SIZE,FILE_SHA256,FILE_DATA,OCR_STATUS,OCR_TEXT,INVOICE_STATUS,CREATED_AT,UPDATED_AT,MALWARE_SCAN_STATUS,MALWARE_SCANNED_AT) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    invoiceId,seller.getSellerId(),name,mime,bytes.length,hash,bytes,ocrStatus,extracted,"NEEDS_REVIEW",LocalDateTime.now(),LocalDateTime.now(),malwareStatus,malwareScannedAt);
        } catch (org.springframework.dao.DuplicateKeyException duplicate) {
            throw new ApiException(HttpStatus.CONFLICT, "This purchase bill was already uploaded");
        }
        if (extracted != null) insertDraftLines(invoiceId, extracted);
        Map<String,Object> response = invoice(invoiceId, seller.getSellerId());
        response.put("documentType", parsed.documentType());
        response.put("message", parsed.documentType().equals("SALES_RECEIPT") ? "This looks like a restaurant/POS sales receipt, not a supplier purchase bill. No inventory products were extracted." : parsed.lines().isEmpty() ? "No reliable product rows were found. Add products manually or upload a clearer supplier bill." : "Bill uploaded. Review every suggested product before adding stock.");
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/sellers/me/purchase-invoices")
    public List<Map<String,Object>> listInvoices(@RequestHeader(value="Authorization", required=false) String authorization) {
        SellerEntity seller=currentSeller(authorization);
        return jdbc.queryForList("SELECT INVOICE_ID,FILE_NAME,OCR_STATUS,INVOICE_STATUS,CREATED_AT FROM SELLER_PURCHASE_INVOICES WHERE SELLER_ID=? AND INVOICE_STATUS='NEEDS_REVIEW' ORDER BY CREATED_AT DESC FETCH FIRST 1 ROW ONLY",seller.getSellerId());
    }

    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/retry-ocr")
    @Transactional
    public Map<String,Object> retryInvoiceOcr(@RequestHeader(value="Authorization", required=false) String authorization, @PathVariable String invoiceId) {
        SellerEntity seller=currentSeller(authorization);
        Map<String,Object> stored=jdbc.queryForMap("SELECT CONTENT_TYPE,FILE_DATA,INVOICE_STATUS FROM SELLER_PURCHASE_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=?", invoiceId, seller.getSellerId());
        if (!"NEEDS_REVIEW".equalsIgnoreCase(Objects.toString(stored.get("INVOICE_STATUS"), "")))
            throw new ApiException(HttpStatus.CONFLICT, "Only the current bill awaiting review can be re-read");
        Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=?", Integer.class, invoiceId);
        if (count!=null && count>0) throw new ApiException(HttpStatus.CONFLICT, "OCR retry is available only before product lines are added");
        byte[] bytes=(byte[])stored.get("FILE_DATA");
        String mime=Objects.toString(stored.get("CONTENT_TYPE"), "");
        String extracted="application/pdf".equalsIgnoreCase(mime)?ocr.extractPdfText(bytes):ocr.extractText(bytes);
        SellerInvoiceLineParser.ParseResult parsed = invoiceLineParser.parse(extracted);
        if (extracted==null || extracted.isBlank() || parsed.lines().isEmpty()) {
            String message=ocr.isConfigured()
                ? "OCR provider returned no readable text. Check Google Cloud Vision API access, billing, permissions and image quality."
                : "Invoice OCR is not configured. Set SELLER_INVOICE_VISION_API_KEY (or APP_SELLER_INVOICE_VISION_API_KEY) on the backend service.";
            jdbc.update("UPDATE SELLER_PURCHASE_INVOICES SET OCR_STATUS='MANUAL_REVIEW',OCR_TEXT=?,UPDATED_AT=? WHERE INVOICE_ID=? AND SELLER_ID=?", extracted, LocalDateTime.now(), invoiceId, seller.getSellerId());
            return Map.of("invoiceId",invoiceId,"ocrStatus","MANUAL_REVIEW","documentType",parsed.documentType(),"message",parsed.documentType().equals("SALES_RECEIPT") ? "This looks like a restaurant/POS sales receipt, not a supplier purchase bill. No inventory products were extracted." : message);
        }
        jdbc.update("UPDATE SELLER_PURCHASE_INVOICES SET OCR_STATUS='EXTRACTED',OCR_TEXT=?,UPDATED_AT=? WHERE INVOICE_ID=? AND SELLER_ID=?", extracted, LocalDateTime.now(), invoiceId, seller.getSellerId());
        insertDraftLines(invoiceId, extracted);
        return Map.of("invoiceId",invoiceId,"ocrStatus","EXTRACTED","documentType",parsed.documentType(),"message","Bill re-read. Review every suggested product before adding stock.");
    }

    @GetMapping("/sellers/me/purchase-invoices/{invoiceId}")
    public Map<String,Object> getInvoice(@RequestHeader(value="Authorization", required=false) String authorization,@PathVariable String invoiceId) {
        SellerEntity seller=currentSeller(authorization);
        return invoice(invoiceId,seller.getSellerId());
    }


    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/items")
    public Map<String,Object> addManualItem(@RequestHeader(value="Authorization", required=false) String authorization,
            @PathVariable String invoiceId,@RequestBody ManualItem request) {
        SellerEntity seller=currentSeller(authorization);
        if(request==null || request.name()==null || request.name().isBlank() || request.name().trim().length()>255
                || request.quantity()==null || request.quantity().compareTo(BigDecimal.ZERO)<=0
                || request.quantity().compareTo(new BigDecimal("1000000"))>0
                || request.purchaseCost()!=null && request.purchaseCost().compareTo(BigDecimal.ZERO)<0
                || request.purchaseCost()!=null && request.purchaseCost().compareTo(new BigDecimal("10000000"))>0
                || request.unit()!=null && (request.unit().isBlank() || request.unit().trim().length()>50))
            throw new ApiException(HttpStatus.BAD_REQUEST,"Enter a product name, valid quantity, unit and non-negative purchase cost");
        Integer owns=jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_PURCHASE_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=? AND INVOICE_STATUS='NEEDS_REVIEW'",Integer.class,invoiceId,seller.getSellerId());
        if(owns==null || owns==0) throw new ApiException(HttpStatus.NOT_FOUND,"Purchase bill draft not found");
        String id="invi-"+UUID.randomUUID();
        Integer line=jdbc.queryForObject("SELECT NVL(MAX(LINE_NUMBER),0)+1 FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=?",Integer.class,invoiceId);
        jdbc.update("INSERT INTO SELLER_PURCHASE_INVOICE_ITEMS (ITEM_ID,INVOICE_ID,LINE_NUMBER,EXTRACTED_NAME,EXTRACTED_QUANTITY,UNIT,PURCHASE_UNIT_COST,CONFIDENCE,REVIEW_STATUS,CREATED_AT,UPDATED_AT) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                id,invoiceId,line,request.name().trim(),request.quantity(),request.unit()==null?"piece":request.unit(),request.purchaseCost(),new BigDecimal("100"),"PENDING",LocalDateTime.now(),LocalDateTime.now());
        return Map.of("itemId",id,"status","PENDING_REVIEW");
    }

    @PutMapping("/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}")
    public Map<String,Object> reviewItem(@RequestHeader(value="Authorization", required=false) String authorization,
            @PathVariable String invoiceId,@PathVariable String itemId,@RequestBody ReviewItem request) {
        SellerEntity seller=currentSeller(authorization);
        if(request==null || request.mrp()==null || request.mrp().compareTo(BigDecimal.ZERO)<=0 || request.sellerPrice()==null || request.sellerPrice().compareTo(BigDecimal.ZERO)<=0
                || request.quantity()==null || request.quantity().compareTo(BigDecimal.ZERO)<=0)
            throw new ApiException(HttpStatus.BAD_REQUEST,"Enter a valid quantity and selling price");
        Map<String,Object> item=jdbc.queryForMap("SELECT i.ITEM_ID,i.EXTRACTED_NAME,i.PURCHASE_UNIT_COST,i.MRP FROM SELLER_PURCHASE_INVOICE_ITEMS i JOIN SELLER_PURCHASE_INVOICES h ON h.INVOICE_ID=i.INVOICE_ID WHERE i.ITEM_ID=? AND i.INVOICE_ID=? AND h.SELLER_ID=? AND i.REVIEW_STATUS='PENDING'",itemId,invoiceId,seller.getSellerId());
        BigDecimal mrp=request.mrp()!=null?request.mrp():(BigDecimal)item.get("MRP");
        BigDecimal cost=(BigDecimal)item.get("PURCHASE_UNIT_COST");
        if(mrp!=null && request.sellerPrice().compareTo(mrp)>0) throw new ApiException(HttpStatus.BAD_REQUEST,"Selling price cannot exceed MRP");
        BigDecimal discount=mrp==null?BigDecimal.ZERO:mrp.subtract(request.sellerPrice()).multiply(new BigDecimal("100")).divide(mrp,2,java.math.RoundingMode.HALF_UP);
        jdbc.update("UPDATE SELLER_PURCHASE_INVOICE_ITEMS SET EXTRACTED_QUANTITY=?,MRP=?,SELLER_PRICE=?,DISCOUNT_PERCENT=?,REVIEW_STATUS='CONFIRMED',UPDATED_AT=? WHERE ITEM_ID=? AND INVOICE_ID=?",
                request.quantity(),mrp,request.sellerPrice(),discount,LocalDateTime.now(),itemId,invoiceId);
        return Map.of("itemId",itemId,"purchaseCost",cost==null?BigDecimal.ZERO:cost,"sellerPrice",request.sellerPrice(),"discountPercent",discount,"estimatedGrossMargin",cost==null?BigDecimal.ZERO:request.sellerPrice().subtract(cost));
    }



    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/items/{itemId}/skip")
    public Map<String,Object> skipItem(@RequestHeader(value="Authorization", required=false) String authorization,
            @PathVariable String invoiceId,@PathVariable String itemId) {
        SellerEntity seller=currentSeller(authorization);
        int changed=jdbc.update("UPDATE SELLER_PURCHASE_INVOICE_ITEMS SET REVIEW_STATUS='SKIPPED',UPDATED_AT=? WHERE ITEM_ID=? AND INVOICE_ID=? AND REVIEW_STATUS='PENDING' AND EXISTS (SELECT 1 FROM SELLER_PURCHASE_INVOICES h WHERE h.INVOICE_ID=? AND h.SELLER_ID=?)",
                LocalDateTime.now(),itemId,invoiceId,invoiceId,seller.getSellerId());
        if(changed==0) throw new ApiException(HttpStatus.NOT_FOUND,"Pending invoice line not found");
        return Map.of("itemId",itemId,"status","SKIPPED");
    }

    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/post-to-inventory")
    @Transactional
    public Map<String,Object> postToInventory(@RequestHeader(value="Authorization", required=false) String authorization,@PathVariable String invoiceId) {
        SellerEntity seller=currentSeller(authorization);
        Integer draftCount=jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_PURCHASE_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=? AND INVOICE_STATUS='NEEDS_REVIEW'",Integer.class,invoiceId,seller.getSellerId());
        if(draftCount==null || draftCount==0) throw new ApiException(HttpStatus.CONFLICT,"This purchase bill is no longer awaiting review. Refresh your bills and try again.");
        List<Map<String,Object>> rows=jdbc.queryForList("SELECT ITEM_ID,EXTRACTED_NAME,EXTRACTED_QUANTITY,UNIT,MRP,SELLER_PRICE FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=? AND REVIEW_STATUS='CONFIRMED' AND CREATED_PRODUCT_ID IS NULL AND EXISTS (SELECT 1 FROM SELLER_PURCHASE_INVOICES h WHERE h.INVOICE_ID=SELLER_PURCHASE_INVOICE_ITEMS.INVOICE_ID AND h.SELLER_ID=?) ORDER BY LINE_NUMBER",invoiceId,seller.getSellerId());
        if(rows.isEmpty()) throw new ApiException(HttpStatus.CONFLICT,"No reviewed products are ready to add");
        if(authorization==null || !authorization.startsWith("Bearer ") || authorization.substring(7).isBlank()) throw new ApiException(HttpStatus.UNAUTHORIZED,"Your seller session has expired. Please sign in again.");
        String token=authorization.substring(7).trim();
        String productCategory=Optional.ofNullable(seller.getCategory()).map(String::trim).filter(value->!value.isEmpty()).orElse("Grocery");
        int added=0;
        for(Map<String,Object> row:rows) {
            BigDecimal mrp=(BigDecimal)row.get("MRP"), price=(BigDecimal)row.get("SELLER_PRICE"), quantity=(BigDecimal)row.get("EXTRACTED_QUANTITY");
            String productName=Objects.toString(row.get("EXTRACTED_NAME"),"").trim();
            if(productName.isEmpty()) throw new ApiException(HttpStatus.CONFLICT,"A confirmed invoice line has no product name. Edit the line before posting.");
            if(mrp==null || price==null || quantity==null) throw new ApiException(HttpStatus.CONFLICT,"Every product needs a quantity, MRP and selling price");
            int stock; try { stock=quantity.intValueExact(); } catch(ArithmeticException ex) { throw new ApiException(HttpStatus.BAD_REQUEST,"Stock must be a whole number; correct the unit quantity before posting"); }
            if(stock<=0) throw new ApiException(HttpStatus.BAD_REQUEST,"Stock quantity must be greater than zero");
            SellerProductRequest request=new SellerProductRequest(productName,productCategory,"Added from reviewed purchase bill",null,mrp,price,BigDecimal.ZERO,stock,Objects.toString(row.get("UNIT"),"piece"),List.of("purchase-invoice"),false);
            ProductResponse product=sellerService.addProduct(token,request);
            int linked=jdbc.update("UPDATE SELLER_PURCHASE_INVOICE_ITEMS SET CREATED_PRODUCT_ID=?,UPDATED_AT=? WHERE ITEM_ID=? AND CREATED_PRODUCT_ID IS NULL",product.productId(),LocalDateTime.now(),row.get("ITEM_ID"));
            if(linked!=1) throw new ApiException(HttpStatus.CONFLICT,"A product line changed while inventory was being posted. Refresh and try again.");
            added++;
        }
        int completed=jdbc.update("UPDATE SELLER_PURCHASE_INVOICES SET INVOICE_STATUS='CONFIRMED',UPDATED_AT=? WHERE INVOICE_ID=? AND SELLER_ID=? AND INVOICE_STATUS='NEEDS_REVIEW'",LocalDateTime.now(),invoiceId,seller.getSellerId());
        if(completed!=1) throw new ApiException(HttpStatus.CONFLICT,"The purchase bill changed while inventory was being posted. Refresh and try again.");
        return Map.of("invoiceId",invoiceId,"productsAdded",added,"status","POSTED");
    }

    @PostMapping("/sellers/me/purchase-invoices/{invoiceId}/complete-review")
    public Map<String,Object> completeReview(@RequestHeader(value="Authorization", required=false) String authorization,@PathVariable String invoiceId) {
        SellerEntity seller=currentSeller(authorization);
        Integer owns=jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_PURCHASE_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=? AND INVOICE_STATUS='NEEDS_REVIEW'",Integer.class,invoiceId,seller.getSellerId());
        if(owns==null || owns==0) throw new ApiException(HttpStatus.NOT_FOUND,"Purchase bill draft not found");
        Integer pending=jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=? AND REVIEW_STATUS='PENDING'",Integer.class,invoiceId);
        Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=? AND REVIEW_STATUS='CONFIRMED'",Integer.class,invoiceId);
        if(pending!=null && pending>0) throw new ApiException(HttpStatus.CONFLICT,"Review or skip every extracted line before finishing");
        if(count==null || count==0) throw new ApiException(HttpStatus.BAD_REQUEST,"Confirm at least one product");
        jdbc.update("UPDATE SELLER_PURCHASE_INVOICES SET INVOICE_STATUS='CONFIRMED',UPDATED_AT=? WHERE INVOICE_ID=? AND SELLER_ID=?",LocalDateTime.now(),invoiceId,seller.getSellerId());
        return Map.of("invoiceId",invoiceId,"status","CONFIRMED","confirmedItems",count,"message","Bill review completed. Inventory publication is not automatic; confirmed rows remain available for stock posting.");
    }

    @GetMapping("/sellers/me/commercial-terms")
    public Map<String,Object> commercialTerms(@RequestHeader(value="Authorization", required=false) String authorization) {
        SellerEntity seller=currentSeller(authorization);
        List<Map<String,Object>> rows=jdbc.queryForList("SELECT PRICING_MODEL,COMMISSION_RATE,MONTHLY_FEE,EFFECTIVE_FROM FROM SELLER_COMMERCIAL_TERMS WHERE SELLER_ID=? AND EFFECTIVE_FROM<=? ORDER BY EFFECTIVE_FROM DESC FETCH FIRST 1 ROW ONLY",seller.getSellerId(),java.sql.Date.valueOf(LocalDate.now(ZoneId.of("Asia/Kolkata"))));
        if(rows.isEmpty()) return Map.of("pricingModel","COMMISSION","commissionRate",BigDecimal.ZERO,"monthlyFee",BigDecimal.ZERO,"status","AWAITING_ADMIN_CONFIGURATION");
        Map<String,Object> row=rows.get(0);
        return Map.of("pricingModel",row.get("PRICING_MODEL"),"commissionRate",row.get("COMMISSION_RATE"),"monthlyFee",row.get("MONTHLY_FEE"),"effectiveFrom",row.get("EFFECTIVE_FROM"));
    }


    @GetMapping("/sellers/me/subscription-invoices")
    public List<Map<String,Object>> subscriptionInvoices(
            @RequestHeader(value="Authorization", required=false) String authorization) {
        SellerEntity seller=currentSeller(authorization);
        return subscriptionBilling.invoices(seller.getSellerId());
    }

    @GetMapping("/sellers/me/commission-ledger")
    public List<Map<String,Object>> commissionLedger(@RequestHeader(value="Authorization", required=false) String authorization) {
        SellerEntity seller=currentSeller(authorization);
        return jdbc.queryForList("SELECT ENTRY_TYPE,BASIS_AMOUNT,RATE,AMOUNT,DESCRIPTION,PERIOD_START,PERIOD_END,CREATED_AT FROM SELLER_COMMISSION_LEDGER WHERE SELLER_ID=? ORDER BY CREATED_AT DESC",seller.getSellerId());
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
    private Map<String,Object> invoice(String id,String sellerId) {
        Map<String,Object> header=jdbc.queryForMap("SELECT INVOICE_ID,FILE_NAME,CONTENT_TYPE,FILE_SIZE,OCR_STATUS,INVOICE_STATUS,CREATED_AT FROM SELLER_PURCHASE_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=?",id,sellerId);
        header.put("items",jdbc.queryForList("SELECT ITEM_ID,LINE_NUMBER,EXTRACTED_NAME,EXTRACTED_QUANTITY,UNIT,PURCHASE_UNIT_COST,MRP,SELLER_PRICE,DISCOUNT_PERCENT,CONFIDENCE,REVIEW_STATUS FROM SELLER_PURCHASE_INVOICE_ITEMS WHERE INVOICE_ID=? ORDER BY LINE_NUMBER",id));
        String extractedText = jdbc.queryForObject("SELECT OCR_TEXT FROM SELLER_PURCHASE_INVOICES WHERE INVOICE_ID=? AND SELLER_ID=?", String.class, id, sellerId);
        SellerInvoiceLineParser.ParseResult parsed = invoiceLineParser.parse(extractedText);
        header.put("documentType", parsed.documentType());
        if (parsed.documentType().equals("SALES_RECEIPT")) header.put("reviewMessage", "This appears to be a point-of-sale receipt, not a supplier purchase bill.");
        return header;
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
