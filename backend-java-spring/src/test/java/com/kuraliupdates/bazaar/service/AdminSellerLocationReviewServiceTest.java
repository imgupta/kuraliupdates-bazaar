package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminSellerLocationReviewServiceTest {
    @Mock private SellerRepository sellerRepository;
    @Mock private JdbcTemplate jdbcTemplate;
    @InjectMocks private AdminSellerLocationReviewService service;

    @Test
    void approvalPersistsVerificationAndAuditWithExistingCoordinates() {
        SellerEntity seller = seller();
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller));
        Map<String, Object> result = service.verifySellerLocation("SELLER-1", Map.of("verified", true), actor());

        assertEquals(true, result.get("locationVerified"));
        assertEquals("APPROVED", result.get("reviewStatus"));
        assertEquals(new BigDecimal("30.5"), result.get("latitude"));
        verify(sellerRepository).save(seller);
        verify(jdbcTemplate).update(startsWith("INSERT INTO ADMIN_ACCOUNT_AUDIT"),
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void reviewCanUpdateCoordinatesBeforeRejectingAndRecordsReason() {
        SellerEntity seller = seller();
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller));
        Map<String, Object> payload = Map.of("latitude", 31.25, "longitude", 75.75,
                "verified", false, "reason", "Pin does not match storefront");
        Map<String, Object> result = service.verifySellerLocation("SELLER-1", payload, actor());

        assertEquals("REJECTED", result.get("reviewStatus"));
        assertEquals(new BigDecimal("31.25"), seller.getLatitude());
        assertFalse(seller.getLocationVerified());
        verify(sellerRepository).save(seller);
        verify(jdbcTemplate).update(startsWith("INSERT INTO ADMIN_ACCOUNT_AUDIT"),
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void approvalRejectsMissingCoordinates() {
        SellerEntity seller = SellerEntity.builder().sellerId("SELLER-1").build();
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.verifySellerLocation("SELLER-1", Map.of("verified", true), actor()));

        assertEquals(400, error.getStatusCode().value());
        assertEquals("Coordinates must be saved before verification", error.getReason());
        verify(sellerRepository, never()).save(any());
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void coordinatesMustBePairedNumericAndWithinLatitudeLongitudeBounds() {
        SellerEntity seller = seller();
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller));

        ResponseStatusException unpaired = assertThrows(ResponseStatusException.class,
                () -> service.verifySellerLocation("SELLER-1", Map.of("latitude", 30.0), actor()));
        assertEquals("Both numeric latitude and longitude are required", unpaired.getReason());

        ResponseStatusException outOfRange = assertThrows(ResponseStatusException.class,
                () -> service.verifySellerLocation("SELLER-1",
                        Map.of("latitude", 91, "longitude", 75, "verified", false, "reason", "Invalid pin"), actor()));
        assertEquals("Coordinates are outside valid latitude/longitude ranges", outOfRange.getReason());
        verify(sellerRepository, never()).save(any());
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void rejectionRequiresNonblankReasonOfAtMostFiveHundredCharacters() {
        SellerEntity seller = seller();
        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller));

        ResponseStatusException missing = assertThrows(ResponseStatusException.class,
                () -> service.verifySellerLocation("SELLER-1", Map.of("verified", false), actor()));
        assertEquals("A reason is required when rejecting a seller location", missing.getReason());

        ResponseStatusException tooLong = assertThrows(ResponseStatusException.class,
                () -> service.verifySellerLocation("SELLER-1",
                        Map.of("verified", false, "reason", "x".repeat(501)), actor()));
        assertEquals("Review reason must be at most 500 characters", tooLong.getReason());
        verify(sellerRepository, never()).save(any());
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void missingSellerAndMissingAdminIdentityKeepTheirHttpStatuses() {
        when(sellerRepository.findById("MISSING")).thenReturn(Optional.empty());
        ResponseStatusException missing = assertThrows(ResponseStatusException.class,
                () -> service.verifySellerLocation("MISSING", Map.of("verified", true), actor()));
        assertEquals(404, missing.getStatusCode().value());

        when(sellerRepository.findById("SELLER-1")).thenReturn(Optional.of(seller()));
        ResponseStatusException forbidden = assertThrows(ResponseStatusException.class,
                () -> service.verifySellerLocation("SELLER-1", Map.of("verified", true), null));
        assertEquals(403, forbidden.getStatusCode().value());
        verify(sellerRepository, never()).save(any());
        verifyNoInteractions(jdbcTemplate);
    }

    private static SellerEntity seller() {
        return SellerEntity.builder().sellerId("SELLER-1").userId("USER-1").email("seller@example.test")
                .latitude(new BigDecimal("30.5")).longitude(new BigDecimal("75.5"))
                .locationVerified(false).build();
    }

    private static UserEntity actor() {
        return UserEntity.builder().userId("ADMIN-1").email("admin@example.test").build();
    }
}
