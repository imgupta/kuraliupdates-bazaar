package com.kuraliupdates.bazaar.service;

import com.kuraliupdates.bazaar.dto.admin.AdminAnalyticsResponse;
import com.kuraliupdates.bazaar.dto.admin.AdminSearchTrendResponse;
import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import com.kuraliupdates.bazaar.repository.DeliveryAgentRepository;
import com.kuraliupdates.bazaar.repository.OrderRepository;
import com.kuraliupdates.bazaar.repository.ProductRepository;
import com.kuraliupdates.bazaar.repository.SearchTrendRepository;
import com.kuraliupdates.bazaar.repository.SellerRepository;
import com.kuraliupdates.bazaar.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminAnalyticsService {
    private final SellerRepository sellerRepository;
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final DeliveryAgentRepository deliveryAgentRepository;
    private final SearchTrendRepository searchTrendRepository;

    @Transactional(readOnly = true)
    public AdminAnalyticsResponse getDemandAnalytics() {
        List<SellerEntity> sellers = sellerRepository.findAll();
        List<OrderEntity> orders = orderRepository.findAll();
        Map<String, Long> productCounts = new HashMap<>();
        Map<String, Long> orderCounts = new HashMap<>();
        Map<String, BigDecimal> revenue = new HashMap<>();
        Map<String, Long> localitySellers = new HashMap<>();
        Map<String, Long> localityProducts = new HashMap<>();
        Map<String, Long> localityOrders = new HashMap<>();

        sellers.forEach(s -> localitySellers.merge(s.getLocality(), 1L, Long::sum));
        productRepository.findAll().forEach(p -> {
            productCounts.merge(p.getCategory(), 1L, Long::sum);
            localityProducts.merge(p.getSeller().getLocality(), 1L, Long::sum);
        });
        BigDecimal totalGmv = BigDecimal.ZERO;
        for (OrderEntity order : orders) {
            String category = order.getSeller().getCategory();
            orderCounts.merge(category, 1L, Long::sum);
            BigDecimal amount = order.getTotalAmount() == null ? BigDecimal.ZERO : order.getTotalAmount();
            revenue.merge(category, amount, BigDecimal::add);
            totalGmv = totalGmv.add(amount);
            localityOrders.merge(order.getDeliveryLocality(), 1L, Long::sum);
        }

        List<AdminAnalyticsResponse.CategoryMetric> categories = productCounts.entrySet().stream()
                .map(e -> new AdminAnalyticsResponse.CategoryMetric(e.getKey(), e.getValue(),
                        orderCounts.getOrDefault(e.getKey(), 0L), revenue.getOrDefault(e.getKey(), BigDecimal.ZERO)))
                .sorted((a, b) -> Long.compare(b.productCount(), a.productCount()))
                .toList();
        List<AdminAnalyticsResponse.LocalityMetric> localities = localitySellers.keySet().stream()
                .map(locality -> new AdminAnalyticsResponse.LocalityMetric(locality,
                        localitySellers.getOrDefault(locality, 0L), localityProducts.getOrDefault(locality, 0L),
                        localityOrders.getOrDefault(locality, 0L)))
                .sorted((a, b) -> Long.compare(b.productCount(), a.productCount()))
                .toList();

        return new AdminAnalyticsResponse(
                sellers.size(),
                sellers.stream().filter(s -> "APPROVED".equalsIgnoreCase(s.getStatus())).count(),
                productRepository.count(),
                orders.size(),
                totalGmv,
                userRepository.findByRoleIgnoreCaseOrderByCreatedAtDesc("BUYER").size(),
                deliveryAgentRepository.findByStatus("ACTIVE").size(),
                categories,
                localities);
    }

    @Transactional(readOnly = true)
    public List<AdminSearchTrendResponse> getSearchTrends() {
        LocalDateTime since = LocalDateTime.now().minusDays(30);
        return searchTrendRepository.findTopSearchesSince(since, PageRequest.of(0, 20)).stream()
                .map(metric -> new AdminSearchTrendResponse(metric.getQuery(), metric.getSearchCount()))
                .toList();
    }
}
