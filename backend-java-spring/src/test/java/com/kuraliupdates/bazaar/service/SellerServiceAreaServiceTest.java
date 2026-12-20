package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.SellerServiceAreaConfigEntity;
import com.kuraliupdates.bazaar.entity.SellerServiceAreaConfigHistoryEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.SellerServiceAreaConfigHistoryRepository;
import com.kuraliupdates.bazaar.repository.SellerServiceAreaConfigRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SellerServiceAreaServiceTest {
    private final SellerServiceAreaConfigRepository repository = mock(SellerServiceAreaConfigRepository.class);
    private final SellerServiceAreaConfigHistoryRepository history = mock(SellerServiceAreaConfigHistoryRepository.class);
    private final SellerServiceAreaService service = new SellerServiceAreaService(repository, history);

    private SellerServiceAreaConfigEntity config() {
        return SellerServiceAreaConfigEntity.builder().configKey("SELLER_REGISTRATION")
                .centerLatitude(new BigDecimal("30.9000000")).centerLongitude(new BigDecimal("76.6400000"))
                .radiusKm(new BigDecimal("10.00")).enabled(1).configVersion(3).updatedBy("seed").build();
    }

    @Test
    void readsConfiguredServiceAreaAndFailsUnavailableWhenMissing() {
        when(repository.findById("SELLER_REGISTRATION")).thenReturn(Optional.of(config()));
        assertEquals(new BigDecimal("10.00"), service.getConfiguration().radiusKm());
        assertEquals(3, service.getConfiguration().version());

        when(repository.findById("SELLER_REGISTRATION")).thenReturn(Optional.empty());
        ApiException error = assertThrows(ApiException.class, service::getConfiguration);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatus());
    }

    @Test
    void updateRoundsCoordinatesAndRadiusIncrementsVersionAndWritesHistory() {
        SellerServiceAreaConfigEntity current = config();
        when(repository.findById("SELLER_REGISTRATION")).thenReturn(Optional.of(current));
        when(repository.save(any(SellerServiceAreaConfigEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.updateConfiguration(new BigDecimal("30.91234567"),
                new BigDecimal("76.65123456"), new BigDecimal("12.345"), false, "admin-1");

        assertEquals(new BigDecimal("30.9123457"), result.centerLatitude());
        assertEquals(new BigDecimal("76.6512346"), result.centerLongitude());
        assertEquals(new BigDecimal("12.35"), result.radiusKm());
        assertFalse(result.enabled());
        assertEquals(4, result.version());
        assertEquals("admin-1", current.getUpdatedBy());
        verify(repository).save(current);
        verify(history).save(argThat(row -> row.getConfigVersion() == 4
                && row.getEnabled() == 0 && "admin-1".equals(row.getUpdatedBy())));
    }

    @Test
    void invalidCoordinatesAndRadiusAreRejectedBeforeRepositoryAccess() {
        ApiException coordinates = assertThrows(ApiException.class, () -> service.updateConfiguration(
                new BigDecimal("91"), BigDecimal.ZERO, BigDecimal.ONE, true, "admin"));
        assertEquals(HttpStatus.BAD_REQUEST, coordinates.getStatus());

        ApiException radius = assertThrows(ApiException.class, () -> service.updateConfiguration(
                BigDecimal.ONE, BigDecimal.ONE, new BigDecimal("100.01"), true, "admin"));
        assertEquals(HttpStatus.BAD_REQUEST, radius.getStatus());
        verifyNoInteractions(repository, history);
    }

    @Test
    void validatesShopInsideEnabledServiceAreaAndRejectsOutsideOrDisabledArea() {
        when(repository.findById("SELLER_REGISTRATION")).thenReturn(Optional.of(config()));
        var eligibility = service.validateSellerLocation(30.901, 76.641);
        assertTrue(eligibility.distanceKm() > 0);
        assertEquals(10.0, eligibility.radiusKm());
        assertEquals(3, eligibility.configVersion());

        ApiException outside = assertThrows(ApiException.class,
                () -> service.validateSellerLocation(31.2, 76.64));
        assertEquals(HttpStatus.BAD_REQUEST, outside.getStatus());

        SellerServiceAreaConfigEntity disabled = config();
        disabled.setEnabled(0);
        when(repository.findById("SELLER_REGISTRATION")).thenReturn(Optional.of(disabled));
        ApiException unavailable = assertThrows(ApiException.class,
                () -> service.validateSellerLocation(30.901, 76.641));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, unavailable.getStatus());
    }

    @Test
    void invalidShopCoordinatesAndMissingConfigurationFailClosed() {
        ApiException invalid = assertThrows(ApiException.class, () -> service.validateSellerLocation(0d, 0d));
        assertEquals(HttpStatus.BAD_REQUEST, invalid.getStatus());

        when(repository.findById("SELLER_REGISTRATION")).thenReturn(Optional.empty());
        ApiException missing = assertThrows(ApiException.class,
                () -> service.validateSellerLocation(30.9, 76.64));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, missing.getStatus());
    }
}
