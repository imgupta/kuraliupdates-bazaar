package com.kuraliupdates.bazaar.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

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

    @Test
    void dispatchableReadyJobProjectionExecutesAgainstTheJpaModel() {
        assertTrue(orderRepository.findDispatchableReadyJobs().isEmpty(),
                "an empty order table must produce no dispatchable jobs");
    }
}
