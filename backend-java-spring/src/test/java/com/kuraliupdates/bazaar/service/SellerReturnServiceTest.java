package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.DeliveryAgentEntity;
import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.exception.ApiException;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SellerReturnServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private DeliveryAgentRepository agents;
    @Mock private SellerCommercialLedgerService ledger;
    @InjectMocks private SellerReturnService service;

    @Test
    void claimRejectsReplayAfterReturnHasAlreadyBeenAssigned() {
        stubAgent();
        stubRiderLock();
        when(jdbc.queryForMap(contains("SELECT * FROM SELLER_RETURN_CASES"), eq("RET-1")))
                .thenReturn(Map.of("STATUS", "PICKUP_ASSIGNED", "DELIVERY_AGENT_ID", "AGENT-1"));

        ApiException error = assertThrows(ApiException.class, () -> service.claim("RET-1", user()));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verify(jdbc, never()).update(contains("UPDATE SELLER_RETURN_CASES"), any(Object[].class));
    }

    @Test
    void pickupRejectsReturnAssignedToAnotherRider() {
        stubAgent();
        stubRiderLock();
        when(jdbc.queryForMap(contains("SELECT * FROM SELLER_RETURN_CASES"), eq("RET-1")))
                .thenReturn(Map.of("STATUS", "PICKUP_ASSIGNED", "DELIVERY_AGENT_ID", "AGENT-OTHER"));

        ApiException error = assertThrows(ApiException.class,
                () -> service.pickup("RET-1", "proof-1234", user()));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
        verify(jdbc, never()).update(contains("UPDATE SELLER_RETURN_CASES"), any(Object[].class));
    }

    @Test
    void pickupRejectsReplayAfterCollection() {
        stubAgent();
        stubRiderLock();
        when(jdbc.queryForMap(contains("SELECT * FROM SELLER_RETURN_CASES"), eq("RET-1")))
                .thenReturn(Map.of("STATUS", "PICKED_UP", "DELIVERY_AGENT_ID", "AGENT-1"));

        ApiException error = assertThrows(ApiException.class,
                () -> service.pickup("RET-1", "proof-1234", user()));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verify(jdbc, never()).update(contains("UPDATE SELLER_RETURN_CASES"), any(Object[].class));
    }

    @Test
    void handoverRejectsReplayAfterSellerHandover() {
        stubAgent();
        stubRiderLock();
        when(jdbc.queryForMap(contains("SELECT * FROM SELLER_RETURN_CASES"), eq("RET-1")))
                .thenReturn(Map.of("STATUS", "HANDED_TO_SELLER", "DELIVERY_AGENT_ID", "AGENT-1"));

        ApiException error = assertThrows(ApiException.class,
                () -> service.handover("RET-1", "seller-proof-1234", user()));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verify(jdbc, never()).update(contains("UPDATE SELLER_RETURN_CASES"), any(Object[].class));
    }

    private void stubAgent() {
        when(agents.findByUserId("rider-user")).thenReturn(Optional.of(
                DeliveryAgentEntity.builder().agentId("AGENT-1").userId("rider-user").status("ACTIVE").build()));
    }

    private void stubRiderLock() {
        when(jdbc.queryForObject(contains("SELECT AGENT_ID FROM DELIVERY_AGENTS"), eq(String.class), eq("AGENT-1")))
                .thenReturn("AGENT-1");
    }

    private UserEntity user() {
        return UserEntity.builder().userId("rider-user").email("rider@example.com").role("DELIVERY").build();
    }
}
