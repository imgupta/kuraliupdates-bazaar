package com.kuraliupdates.bazaar.controller;

import com.kuraliupdates.bazaar.config.SecurityConfig;
import com.kuraliupdates.bazaar.config.SessionAuthenticationFilter;
import com.kuraliupdates.bazaar.entity.UserEntity;
import jakarta.servlet.http.Cookie;
import com.kuraliupdates.bazaar.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AdminController.class)
@Import({SecurityConfig.class, SessionAuthenticationFilter.class})
class AdminControllerSecurityTest {
    @Autowired private MockMvc mockMvc;
    @MockitoBean private AuthService authService;
    @MockitoBean private AdminMfaService adminMfaService;
    @MockitoBean private DailyHelpService dailyHelpService;
    @MockitoBean private ReturnPolicyService returnPolicyService;
    @MockitoBean private DailyHelpConfigurationService dailyHelpConfigurationService;
    @MockitoBean private DeliveryConfigurationService deliveryConfigurationService;
    @MockitoBean private AdminSellerLocationReviewService locationReviewService;
    @MockitoBean private AdminAccountManagementService accountService;
    @MockitoBean private AdminSellerOperationsService sellerOperationsService;
    @MockitoBean private AdminAnalyticsService analyticsService;

    @Test
    void anonymousAndBuyerSessionsCannotReadOrMutateAdminOperations() throws Exception {
        mockMvc.perform(get("/admin/buyers")).andExpect(status().is4xxClientError());
        mockMvc.perform(post("/admin/sellers/seller-1/approve")).andExpect(status().is4xxClientError());

        when(authService.requireUser("buyer-session")).thenReturn(user("buyer-1", "BUYER"));
        mockMvc.perform(get("/admin/buyers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer buyer-session"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/sellers/seller-1/approve")
                .header(HttpHeaders.AUTHORIZATION, "Bearer buyer-session"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(sellerOperationsService, accountService, analyticsService);
    }

    @Test
    void adminSessionCanReadAdminDirectoryAndAccountRoutes() throws Exception {
        when(authService.requireUser("admin-session")).thenReturn(user("admin-1", "ADMIN"));
        when(adminMfaService.isStepUpValid("admin-1", "admin-session", "step-up")).thenReturn(true);
        when(sellerOperationsService.getBuyers()).thenReturn(List.of());
        when(accountService.getAccountDirectory("buyer")).thenReturn(List.of());

        mockMvc.perform(get("/admin/buyers")
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-session")
                .cookie(new Cookie(AdminMfaController.STEP_UP_COOKIE, "step-up")))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        mockMvc.perform(get("/admin/accounts").param("search", "buyer")
                .header(HttpHeaders.AUTHORIZATION, "Bearer admin-session")
                .cookie(new Cookie(AdminMfaController.STEP_UP_COOKIE, "step-up")))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(sellerOperationsService).getBuyers();
        verify(accountService).getAccountDirectory("buyer");
    }

    private UserEntity user(String id, String role) {
        return UserEntity.builder().userId(id).email(id + "@example.test")
                .name(id).role(role).build();
    }
}
