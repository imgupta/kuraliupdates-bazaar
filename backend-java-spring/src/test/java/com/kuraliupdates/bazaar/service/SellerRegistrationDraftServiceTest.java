package com.kuraliupdates.bazaar.service;

import tools.jackson.databind.json.JsonMapper;
import com.kuraliupdates.bazaar.entity.SellerRegistrationDraftEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerRegistrationDraftRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SellerRegistrationDraftServiceTest {
    private SellerRegistrationDraftRepository repository;
    private SellerRegistrationDraftService service;

    @BeforeEach
    void setUp() {
        repository = mock(SellerRegistrationDraftRepository.class);
        service = new SellerRegistrationDraftService(repository, JsonMapper.builder().build());
        when(repository.findById("user-1")).thenReturn(Optional.empty());
        when(repository.save(any(SellerRegistrationDraftEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void saveRecursivelyRemovesCredentialsAndUploadedFilePayloads() throws Exception {
        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("shopName", "Kurali Store");
        nested.put("emailOtp", "123456");
        nested.put("access_token", "secret");
        nested.put("documentData", "base64-secret");
        nested.put("shopPhotoDataUrl", "data:image/jpeg;base64,secret");
        nested.put("password", "password-secret");
        nested.put("sessionId", "session-secret");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("currentStep", 3);
        payload.put("storeName", "Kurali Store");
        payload.put("location", nested);
        payload.put("shopFrontPhoto", "base64-photo");
        payload.put("certificateFileContent", "base64-certificate");
        payload.put("authorization", "Bearer secret");
        payload.put("uploads", java.util.List.of(Map.of(
                "imageBase64", "base64-image", "fileData", "base64-file",
                "displayName", "shop-front.jpg", "nested", Map.of("refreshToken", "secret"))));
        payload.put("agreementAccepted", true);

        service.save("user-1", payload);

        var captor = org.mockito.ArgumentCaptor.forClass(SellerRegistrationDraftEntity.class);
        verify(repository).save(captor.capture());
        Map<?, ?> stored = JsonMapper.builder().build().readValue(captor.getValue().getDraftJson(), Map.class);
        Map<?, ?> storedLocation = (Map<?, ?>) stored.get("location");
        assertEquals("Kurali Store", stored.get("storeName"));
        assertEquals("Kurali Store", storedLocation.get("shopName"));
        assertFalse(stored.containsKey("shopFrontPhoto"));
        assertFalse(storedLocation.containsKey("emailOtp"));
        assertFalse(storedLocation.containsKey("access_token"));
        assertFalse(storedLocation.containsKey("documentData"));
        assertFalse(storedLocation.containsKey("shopPhotoDataUrl"));
        assertFalse(storedLocation.containsKey("password"));
        assertFalse(storedLocation.containsKey("sessionId"));
        assertFalse(stored.containsKey("certificateFileContent"));
        assertFalse(stored.containsKey("authorization"));
        Map<?,?> storedUpload = (Map<?,?>) ((java.util.List<?>) stored.get("uploads")).get(0);
        assertFalse(storedUpload.containsKey("imageBase64"));
        assertFalse(storedUpload.containsKey("fileData"));
        assertEquals("shop-front.jpg", storedUpload.get("displayName"));
        assertFalse(((Map<?,?>) storedUpload.get("nested")).containsKey("refreshToken"));
    }

    @Test
    void rejectsStepsOutsideWizardRange() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("currentStep", 6);
        assertThrows(ApiException.class, () -> service.save("user-1", payload));
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsLegacyFifthStepAfterFourStepWizardSimplification() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("currentStep", 5);
        assertThrows(ApiException.class, () -> service.save("user-1", payload));
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsSerializedDraftOverOneHundredThousandCharactersBeforePersistence() {
        Map<String,Object> payload = new LinkedHashMap<>();
        payload.put("currentStep", 2);
        payload.put("storeName", "x".repeat(100_100));

        ApiException error = assertThrows(ApiException.class, () -> service.save("user-1", payload));

        assertEquals(org.springframework.http.HttpStatus.PAYLOAD_TOO_LARGE, error.getStatus());
        verify(repository, never()).save(any());
    }

    @Test
    void returnsEmptyDraftForNewAccount() {
        assertEquals(Map.of("exists", false), service.get("user-1"));
    }
}
