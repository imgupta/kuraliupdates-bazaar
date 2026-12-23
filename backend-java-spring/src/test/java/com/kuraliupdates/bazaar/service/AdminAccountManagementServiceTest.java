package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.entity.UserEntity;
import com.kuraliupdates.bazaar.repository.DailyHelpProfessionalRepository;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminAccountManagementServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private SellerRepository sellerRepository;
    @Mock private DeliveryAgentRepository deliveryAgentRepository;
    @Mock private DailyHelpProfessionalRepository dailyHelpProfessionalRepository;
    @Mock private JdbcTemplate jdbcTemplate;
    @InjectMocks private AdminAccountManagementService service;

    @Test
    void accountDirectoryPreservesRoleAndStatusProjection() {
        UserEntity user = user("BUYER-1", "buyer@example.test", "9876543210", "BUYER", 0);
        when(userRepository.findAllByOrderByCreatedAtDesc()).thenReturn(java.util.List.of(user));
        when(sellerRepository.findByEmailIgnoreCase(user.getEmail())).thenReturn(Optional.empty());
        when(deliveryAgentRepository.findByEmail(user.getEmail())).thenReturn(Optional.empty());
        when(dailyHelpProfessionalRepository.findByPhone(user.getPhone())).thenReturn(Optional.empty());

        var rows = service.getAccountDirectory("buyer");
        assertEquals(1, rows.size());
        assertEquals(java.util.List.of("BUYER"), rows.get(0).get("roles"));
        assertEquals("ACTIVE", rows.get(0).get("accountStatus"));
    }

    @Test
    void buyerUpdateKeepsEmailAndPhoneUniquenessChecks() {
        UserEntity target = user("BUYER-1", "old@example.test", "9876543210", "BUYER", 0);
        when(userRepository.findById("BUYER-1")).thenReturn(Optional.of(target));
        when(userRepository.findByEmail("new@example.test")).thenReturn(Optional.empty());
        when(userRepository.findByPhone("9876543211")).thenReturn(Optional.empty());
        var result = service.updateBuyerDetails("BUYER-1", Map.of(
                "name", "Buyer", "email", "new@example.test", "phone", "9876543211",
                "locality", "Kurali", "address", "Main Road", "formattedAddress", "Main Road, Kurali"), admin());

        assertEquals(200, result.status());
        assertEquals("new@example.test", result.body().get("email"));
        verify(userRepository).save(target);
        verify(jdbcTemplate).update(startsWith("INSERT INTO ADMIN_ACCOUNT_AUDIT"), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void buyerUpdateRejectsDuplicateContactWithoutPersistence() {
        UserEntity target = user("BUYER-1", "old@example.test", "9876543210", "BUYER", 0);
        UserEntity other = user("BUYER-2", "taken@example.test", "9876543212", "BUYER", 0);
        when(userRepository.findById("BUYER-1")).thenReturn(Optional.of(target));
        when(userRepository.findByEmail("taken@example.test")).thenReturn(Optional.of(other));
        var result = service.updateBuyerDetails("BUYER-1", Map.of(
                "name", "Buyer", "email", "taken@example.test", "phone", "9876543211",
                "locality", "Kurali", "address", "Main Road", "formattedAddress", "Main Road, Kurali"), admin());

        assertEquals(409, result.status());
        assertEquals("This email address is already used by another account.", result.body().get("message"));
        verify(userRepository, never()).save(any());
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void suspendingAccountRevokesSessionsAndWritesAuditAtomically() {
        UserEntity target = user("BUYER-1", "buyer@example.test", "9876543210", "BUYER", 0);
        when(userRepository.findById("BUYER-1")).thenReturn(Optional.of(target));
        when(jdbcTemplate.update(eq("DELETE FROM USER_SESSIONS WHERE USER_ID = ?"), eq("BUYER-1"))).thenReturn(3);
        var result = service.updateAccountStatus("BUYER-1", Map.of("status", "SUSPENDED", "reason", "Fraud review"), admin());

        assertEquals(200, result.status());
        assertEquals(true, result.body().get("sessionsRevoked"));
        assertEquals("SUSPENDED", target.getAccountStatus());
        verify(jdbcTemplate).update(startsWith("INSERT INTO ADMIN_ACCOUNT_AUDIT"), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void accountStatusRejectsSelfMutationAndReasonlessSuspension() {
        UserEntity target = user("ADMIN-1", "admin@example.test", "9876543210", "ADMIN", 1);
        when(userRepository.findById("ADMIN-1")).thenReturn(Optional.of(target));
        var self = service.updateAccountStatus("ADMIN-1", Map.of("status", "SUSPENDED", "reason", "test"), target);
        assertEquals(400, self.status());
        assertEquals("You cannot suspend, revoke, or modify your own admin account.", self.body().get("message"));

        when(userRepository.findById("BUYER-1")).thenReturn(Optional.of(user("BUYER-1", "buyer@example.test", "9876543211", "BUYER", 0)));
        var missingReason = service.updateAccountStatus("BUYER-1", Map.of("status", "SUSPENDED"), admin());
        assertEquals(400, missingReason.status());
        verify(userRepository, never()).save(any());
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void revokeSessionsAuditsAndReturnsDeletedCount() {
        UserEntity target = user("BUYER-1", "buyer@example.test", "9876543210", "BUYER", 0);
        when(userRepository.findById("BUYER-1")).thenReturn(Optional.of(target));
        when(jdbcTemplate.update(eq("DELETE FROM USER_SESSIONS WHERE USER_ID = ?"), eq("BUYER-1"))).thenReturn(2);

        var result = service.revokeAccountSessions("BUYER-1", admin());
        assertEquals(200, result.status());
        assertEquals(2, result.body().get("sessionsRevoked"));
        verify(jdbcTemplate).update(startsWith("INSERT INTO ADMIN_ACCOUNT_AUDIT"), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void accountAuditDoesNotReadWhenTargetDoesNotExist() {
        when(userRepository.existsById("missing")).thenReturn(false);
        var result = service.getAccountAudit("missing");
        assertEquals(404, result.status());
        verify(jdbcTemplate, never()).queryForList(anyString(), any(Object[].class));
    }

    private static UserEntity user(String id, String email, String phone, String role, int adminFlag) {
        return UserEntity.builder().userId(id).email(email).phone(phone).name("Test User")
                .role(role).isAdmin(adminFlag).build();
    }

    private static UserEntity admin() {
        return user("ADMIN-1", "admin@example.test", "9876543212", "ADMIN", 1);
    }

    @Test
    void buyerUpdateRejectsLongAdversarialPhoneInputWithoutRegexBacktrackingOrPersistence() {
        UserEntity target = user("BUYER-1", "old@example.test", "9876543210", "BUYER", 0);
        when(userRepository.findById("BUYER-1")).thenReturn(Optional.of(target));
        String adversarial = "!@!.".repeat(25_000);
        var result = service.updateBuyerDetails("BUYER-1", Map.of(
                "name", "Buyer", "email", "new@example.test", "phone", adversarial,
                "locality", "Kurali", "address", "Main Road", "formattedAddress", "Main Road, Kurali"), admin());

        assertEquals(400, result.status());
        assertEquals("Enter a valid 10-digit mobile number.", result.body().get("message"));
        verify(userRepository, never()).save(any());
        verifyNoInteractions(jdbcTemplate);
    }

}
