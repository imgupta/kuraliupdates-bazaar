package com.kuraliupdates.bazaar.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SellerInvoiceOcrServiceTest {
    @Test
    void missingVisionCredentialLeavesImageForManualReview() {
        SellerInvoiceOcrService service = new SellerInvoiceOcrService(new ObjectMapper(), "");
        assertNull(service.extractText(new byte[]{1,2,3}));
    }
}
