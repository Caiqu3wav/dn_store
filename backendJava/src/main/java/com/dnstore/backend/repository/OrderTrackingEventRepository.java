package com.dnstore.backend.repository;

import com.dnstore.backend.model.OrderTrackingEvent;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderTrackingEventRepository extends JpaRepository<OrderTrackingEvent, UUID> {

    List<OrderTrackingEvent> findByOrder_IdOrderByOccurredAtAsc(UUID orderId);

    List<OrderTrackingEvent> findByOrder_IdInOrderByOccurredAtAsc(Collection<UUID> orderIds);
}
