package com.kuraliupdates.bazaar.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;

/** Google Cloud Vision OCR adapter. OCR output is untrusted and always requires seller review. */
@Service
public class SellerInvoiceOcrService {
    private final ObjectMapper mapper;
    private final String apiKey;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public SellerInvoiceOcrService(ObjectMapper mapper,
            @Value("${app.seller-invoice.vision-api-key:}") String apiKey) {
        this.mapper = mapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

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
            if (response.statusCode() < 200 || response.statusCode() >= 300) return null;
            JsonNode responseRoot = mapper.readTree(response.body());
            JsonNode text = responseRoot.path("responses").path(0).path("fullTextAnnotation").path("text");
            return text.isMissingNode() || text.isNull() ? null : text.asText();
        } catch (Exception ignored) {
            return null;
        }
    }
}
