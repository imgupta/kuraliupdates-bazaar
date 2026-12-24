package com.kuraliupdates.bazaar.repository;

import com.kuraliupdates.bazaar.entity.DeliveryAgentEntity;
import com.kuraliupdates.bazaar.entity.OrderEntity;
import com.kuraliupdates.bazaar.entity.SellerEntity;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:dispatchable_jobs;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
})
class OrderRepositoryDispatchableJobsTest {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private EntityManager entityManager;

    private SellerEntity seller;

    @BeforeEach
    void createSeller() {
        seller = SellerEntity.builder()
                .sellerId("SELLER-1").userId("SELLER-USER-1").storeName("Test Store").ownerName("Owner")
                .email("seller@example.com").phone("9876543210").category("GROCERY")
                .address("1 Test Street").locality("Kurali").status("APPROVED")
                .build();
        entityManager.persist(seller);
        entityManager.flush();
    }

    @Test
    void dispatchableReadyJobProjectionExecutesAgainstTheJpaModel() {
        assertTrue(orderRepository.findDispatchableReadyJobs().isEmpty(),
                "an empty order table must produce no dispatchable jobs");
    }

    @Test
    void includesStandaloneAndSingleSellerCheckoutReadyOrders() {
        persistOrder("STANDALONE", null, "READY_FOR_PICKUP", "DELIVERY", null);
        persistOrder("SINGLE", "CHECKOUT-SINGLE", "READY_FOR_PICKUP", "DELIVERY", null);
        entityManager.flush();
        entityManager.clear();

        assertEquals(List.of("SINGLE", "STANDALONE"),
                orderRepository.findDispatchableReadyJobs().stream()
                        .map(OrderEntity::getOrderId).sorted().toList());
    }

    @Test
    void withholdsEveryMultiSellerCheckoutChildUntilAllChildrenAreReady() {
        persistOrder("GROUP-READY", "CHECKOUT-MULTI", "READY_FOR_PICKUP", "DELIVERY", null);
        persistOrder("GROUP-WAITING", "CHECKOUT-MULTI", "ACCEPTED_BY_SELLER", "DELIVERY", null);
        entityManager.flush();
        entityManager.clear();

        assertTrue(orderRepository.findDispatchableReadyJobs().isEmpty());

        OrderEntity waiting = entityManager.find(OrderEntity.class, "GROUP-WAITING");
        waiting.setStatus("READY_FOR_PICKUP");
        entityManager.flush();
        entityManager.clear();

        assertEquals(List.of("GROUP-READY", "GROUP-WAITING"),
                orderRepository.findDispatchableReadyJobs().stream()
                        .map(OrderEntity::getOrderId).sorted().toList());
    }

    @Test
    void withholdsMultiSellerCheckoutWhenAnySiblingIsAssignedOrStorePickup() {
        DeliveryAgentEntity agent = DeliveryAgentEntity.builder()
                .agentId("AGENT-1").userId("AGENT-USER-1").fullName("Rider").phone("9876500001")
                .email("rider@example.com").vehicleType("Bike").vehicleNumber("PB01AA0001")
                .licenseNumber("LIC-1").currentLocality("Kurali").status("ACTIVE")
                .build();
        entityManager.persist(agent);
        persistOrder("ASSIGN-READY", "CHECKOUT-ASSIGNED", "READY_FOR_PICKUP", "DELIVERY", null);
        persistOrder("ASSIGN-TAKEN", "CHECKOUT-ASSIGNED", "READY_FOR_PICKUP", "DELIVERY", agent);
        persistOrder("PICKUP-READY", "CHECKOUT-PICKUP", "READY_FOR_PICKUP", "DELIVERY", null);
        persistOrder("PICKUP-STORE", "CHECKOUT-PICKUP", "READY_FOR_PICKUP", "STORE_PICKUP", null);
        entityManager.flush();
        entityManager.clear();

        assertTrue(orderRepository.findDispatchableReadyJobs().isEmpty());
    }

    @Test
    void excludesStorePickupAndNonReadyStandaloneOrders() {
        persistOrder("STORE-PICKUP", null, "READY_FOR_PICKUP", "STORE_PICKUP", null);
        persistOrder("NOT-READY", null, "ACCEPTED_BY_SELLER", "DELIVERY", null);
        persistOrder("DELIVERED", null, "DELIVERED", "DELIVERY", null);
        entityManager.flush();
        entityManager.clear();

        assertTrue(orderRepository.findDispatchableReadyJobs().isEmpty());
    }

    private void persistOrder(String id, String checkoutGroup, String status,
            String fulfilmentMode, DeliveryAgentEntity agent) {
        OrderEntity order = OrderEntity.builder()
                .orderId(id).buyerName("Buyer").buyerPhone("9876512345")
                .deliveryAddress("2 Buyer Street").deliveryLocality("Kurali")
                .seller(seller).checkoutGroupId(checkoutGroup).status(status)
                .fulfilmentMode(fulfilmentMode).subtotal(new BigDecimal("100.00"))
                .totalAmount(new BigDecimal("100.00")).paymentMethod("COD")
                .paymentStatus("PENDING").deliveryOtp("1234").deliveryAgent(agent)
                .build();
        entityManager.persist(order);
    }
}
