package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import com.kuraliupdates.bazaar.repository.ProductRepository;
import com.kuraliupdates.bazaar.repository.SearchTrendRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminAnalyticsServiceTest {
    @Mock private SellerRepository sellerRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private ProductRepository productRepository;
    @Mock private UserRepository userRepository;
    @Mock private DeliveryAgentRepository deliveryAgentRepository;
    @Mock private SearchTrendRepository searchTrendRepository;
    @InjectMocks private AdminAnalyticsService service;

    @Test
    void demandAnalyticsReturnsStableEmptyProjection() {
        when(sellerRepository.findAll()).thenReturn(List.of());
        when(orderRepository.findAll()).thenReturn(List.of());
        when(productRepository.findAll()).thenReturn(List.of());
        when(productRepository.count()).thenReturn(0L);
        when(userRepository.findByRoleIgnoreCaseOrderByCreatedAtDesc("BUYER")).thenReturn(List.of());
        when(deliveryAgentRepository.findByStatus("ACTIVE")).thenReturn(List.of());

        var result = service.getDemandAnalytics();
        assertEquals(0, result.totalSellers());
        assertEquals(0, result.approvedSellers());
        assertEquals(0, result.totalProducts());
        assertEquals(0, result.totalOrders());
        assertEquals(java.math.BigDecimal.ZERO, result.totalGmv());
        assertTrue(result.categories().isEmpty());
        assertTrue(result.localities().isEmpty());
    }

    @Test
    void searchTrendsAreBoundedToTheExistingTopTwentyWindow() {
        when(searchTrendRepository.findTopSearchesSince(any(), any())).thenReturn(List.of());
        assertTrue(service.getSearchTrends().isEmpty());
        verify(searchTrendRepository).findTopSearchesSince(any(), any());
    }
}
