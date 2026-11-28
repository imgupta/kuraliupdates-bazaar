package com.kuraliupdates.bazaar.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.rendering.PDFRenderer;
import java.util.Base64;

/** Google Cloud Vision OCR adapter. OCR output is untrusted and always requires seller review. */
@Service
public class SellerInvoiceOcrService {
    private static final Logger log = LoggerFactory.getLogger(SellerInvoiceOcrService.class);
    private final ObjectMapper mapper;
    private final String apiKey;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public SellerInvoiceOcrService(ObjectMapper mapper,
            @Value("${app.seller-invoice.vision-api-key:}") String apiKey) {
        this.mapper = mapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    /**
     * Extracts a text layer locally first. For scanned PDFs, renders at most ten
     * pages and sends each page through the same optional Vision OCR adapter.
     * The seller still reviews every parsed line before stock is posted.
     */
    public String extractPdfText(byte[] pdf) {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            String embeddedText = new PDFTextStripper().getText(document);
            if (embeddedText != null && !embeddedText.isBlank()) return embeddedText;
            if (apiKey.isBlank()) return null;
            PDFRenderer renderer = new PDFRenderer(document);
            StringBuilder extracted = new StringBuilder();
            int pages = Math.min(document.getNumberOfPages(), 10);
            for (int page = 0; page < pages; page++) {
                ByteArrayOutputStream png = new ByteArrayOutputStream();
                ImageIO.write(renderer.renderImageWithDPI(page, 150), "png", png);
                String pageText = extractText(png.toByteArray());
                if (pageText != null && !pageText.isBlank()) {
                    if (!extracted.isEmpty()) extracted.append('\n');
                    extracted.append(pageText);
                }
            }
            return extracted.isEmpty() ? null : extracted.toString();
        } catch (Exception failure) {
            log.warn("Invoice PDF text extraction failed ({})", failure.getClass().getSimpleName());
            return null;
        }
    }

    public boolean isConfigured() { return !apiKey.isBlank(); }

    public String extractText(byte[] image) {
        if (apiKey.isBlank()) return null;
        try {
            ObjectNode root = mapper.createObjectNode();
            ObjectNode requestNode = root.putArray("requests").addObject();
            requestNode.putObject("image").put("content", Base64.getEncoder().encodeToString(image));
            requestNode.putArray("features").addObject().put("type", "DOCUMENT_TEXT_DETECTION");
            String body = root.toString();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://vision.googleapis.com/v1/images:annotate?key=" + apiKey))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("Google Vision OCR request failed with HTTP status {}", response.statusCode());
                return null;
            }
            JsonNode responseRoot = mapper.readTree(response.body());
            JsonNode text = responseRoot.path("responses").path(0).path("fullTextAnnotation").path("text");
            return text.isMissingNode() || text.isNull() ? null : text.asText();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            log.warn("Google Vision OCR request was interrupted");
            return null;
        } catch (Exception failure) {
            log.warn("Google Vision OCR request failed ({})", failure.getClass().getSimpleName());
            return null;
        }
    }
}
