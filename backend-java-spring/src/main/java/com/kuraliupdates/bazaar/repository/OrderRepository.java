package com.kuraliupdates.bazaar.repository;

import com.kuraliupdates.bazaar.entity.OrderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface OrderRepository extends JpaRepository<OrderEntity, String> {

    List<OrderEntity> findBySeller_SellerId(String sellerId);

    List<OrderEntity> findByStatus(String status);

    @Query("""
            select o from OrderEntity o
              left join fetch o.seller
             where o.status = 'READY_FOR_PICKUP'
               and upper(o.fulfilmentMode) <> 'STORE_PICKUP'
               and o.deliveryAgent is null
               and (
                    o.checkoutGroupId is null
                    or not exists (
                        select sibling.orderId from OrderEntity sibling
                         where sibling.checkoutGroupId = o.checkoutGroupId
                           and (
                                coalesce(sibling.status, 'UNKNOWN') <> 'READY_FOR_PICKUP'
                                or sibling.deliveryAgent is not null
                                or upper(coalesce(sibling.fulfilmentMode, 'UNKNOWN')) = 'STORE_PICKUP'
                           )
                    )
               )
            """)
    List<OrderEntity> findDispatchableReadyJobs();

    List<OrderEntity> findByCheckoutGroupIdOrderByPlacedAtAsc(String checkoutGroupId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from OrderEntity o where o.checkoutGroupId = :checkoutGroupId order by o.placedAt asc")
    List<OrderEntity> findLockedByCheckoutGroupId(@Param("checkoutGroupId") String checkoutGroupId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from OrderEntity o where o.orderId = :orderId")
    Optional<OrderEntity> findLockedByOrderId(@Param("orderId") String orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from OrderEntity o where o.orderId = :orderId")
    Optional<OrderEntity> findLockedForDeliveryVerification(@Param("orderId") String orderId);

    List<OrderEntity> findByDeliveryAgent_AgentId(String agentId);

    List<OrderEntity> findByBuyerEmail(String buyerEmail);

    List<OrderEntity> findByBuyerUserIdOrderByPlacedAtDesc(String buyerUserId);

    @Query("SELECT COUNT(o) FROM OrderEntity o WHERE o.seller.sellerId = :sellerId")
    long countBySellerId(@Param("sellerId") String sellerId);
}
