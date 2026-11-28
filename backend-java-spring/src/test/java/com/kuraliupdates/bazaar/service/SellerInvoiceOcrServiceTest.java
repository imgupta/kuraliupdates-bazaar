package com.kuraliupdates.bazaar.service;

import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayOutputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

class SellerInvoiceOcrServiceTest {
    @Test
    void searchablePdfTextIsExtractedWithoutExternalOcrCredentials() throws Exception {
        byte[] pdf;
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700);
                content.showText("Rice 25 kg Rs 1200");
                content.endText();
            }
            document.save(output);
            pdf = output.toByteArray();
        }
        SellerInvoiceOcrService service = new SellerInvoiceOcrService(new ObjectMapper(), "");
        assertTrue(service.extractPdfText(pdf).contains("Rice 25 kg Rs 1200"));
    }

    @Test
    void missingVisionCredentialLeavesImageForManualReview() {
        SellerInvoiceOcrService service = new SellerInvoiceOcrService(new ObjectMapper(), "");
        assertNull(service.extractText(new byte[]{1,2,3}));
    }
}
