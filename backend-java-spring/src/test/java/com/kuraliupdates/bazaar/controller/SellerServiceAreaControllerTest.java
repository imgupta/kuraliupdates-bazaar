package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.service.SellerServiceAreaService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SellerServiceAreaControllerTest {
    private final SellerServiceAreaService service = mock(SellerServiceAreaService.class);
    private final SellerServiceAreaController controller = new SellerServiceAreaController(service);

    private UsernamePasswordAuthenticationToken admin() {
        UserEntity user = UserEntity.builder().userId("admin-1").role("ADMIN").build();
        return new UsernamePasswordAuthenticationToken(user, "session",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void publicReadReturnsServiceAreaProjectionWithoutAuthentication() {
        var expected = new SellerServiceAreaService.ServiceAreaView(
                new BigDecimal("30.9000000"), new BigDecimal("76.6400000"),
                new BigDecimal("10.00"), true, 4, null);
        when(service.getConfiguration()).thenReturn(expected);

        assertSame(expected, controller.getConfiguration());
        verify(service).getConfiguration();
    }

    @Test
    void updateRequiresAdminAuthorityAndDoesNotCallServiceForOtherRoles() {
        var buyer = new UsernamePasswordAuthenticationToken("buyer-1", "session",
                List.of(new SimpleGrantedAuthority("ROLE_BUYER")));
        var request = new SellerServiceAreaController.UpdateServiceAreaRequest(
                new BigDecimal("30.9"), new BigDecimal("76.64"), new BigDecimal("10"), true);

        ApiException error = assertThrows(ApiException.class, () -> controller.updateConfiguration(request, buyer));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
        assertThrows(ApiException.class, () -> controller.updateConfiguration(request, null));
        verifyNoInteractions(service);
    }

    @Test
    void adminUpdatePassesRequestAndAuthenticatedActorToService() {
        var request = new SellerServiceAreaController.UpdateServiceAreaRequest(
                new BigDecimal("30.9"), new BigDecimal("76.64"), new BigDecimal("10"), false);
        var expected = new SellerServiceAreaService.ServiceAreaView(
                new BigDecimal("30.9000000"), new BigDecimal("76.6400000"),
                new BigDecimal("10.00"), false, 5, null);
        when(service.updateConfiguration(request.centerLatitude(), request.centerLongitude(),
                request.radiusKm(), request.enabled(), "admin-1")).thenReturn(expected);

        assertSame(expected, controller.updateConfiguration(request, admin()));

        verify(service).updateConfiguration(request.centerLatitude(), request.centerLongitude(),
                request.radiusKm(), false, "admin-1");
    }
}
