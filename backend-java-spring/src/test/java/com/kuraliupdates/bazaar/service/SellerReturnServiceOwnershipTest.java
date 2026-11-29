package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SellerReturnServiceOwnershipTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private DeliveryAgentRepository agents;
    @Mock private SellerCommercialLedgerService sellerCommercialLedgerService;
    @InjectMocks private SellerReturnService service;

    @Test
    void sellerCannotApproveAnotherStoresReturn() {
        when(jdbc.queryForMap(contains("WHERE RETURN_ID=? AND SELLER_ID=? FOR UPDATE"), any(Object[].class)))
                .thenThrow(new EmptyResultDataAccessException(1));

        ApiException error = assertThrows(ApiException.class,
                () -> service.sellerDecision("SELLER-OTHER", "RET-OWNED-BY-ANOTHER", true,
                        null, "seller-user"));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void sellerCannotConfirmReceiptForAnotherStoresReturn() {
        when(jdbc.queryForMap(contains("WHERE RETURN_ID=? AND SELLER_ID=? FOR UPDATE"), any(Object[].class)))
                .thenThrow(new EmptyResultDataAccessException(1));

        ApiException error = assertThrows(ApiException.class,
                () -> service.sellerConfirmReceipt("SELLER-OTHER", "RET-OWNED-BY-ANOTHER",
                        1, "GOOD", null, "seller-user"));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void sellerCannotCompleteRefundForAnotherStoresReturn() {
        when(jdbc.queryForMap(contains("WHERE RETURN_ID=? AND SELLER_ID=? FOR UPDATE"), any(Object[].class)))
                .thenThrow(new EmptyResultDataAccessException(1));

        ApiException error = assertThrows(ApiException.class,
                () -> service.sellerRefund("SELLER-OTHER", "RET-OWNED-BY-ANOTHER", "COMPLETE",
                        "UPI", "UTR-123456", "seller-user"));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }
}
