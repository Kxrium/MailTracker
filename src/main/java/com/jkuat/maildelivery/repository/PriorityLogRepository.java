package com.jkuat.maildelivery.repository;

import com.jkuat.maildelivery.model.PriorityLog;
import com.jkuat.maildelivery.model.DeliveryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface PriorityLogRepository extends JpaRepository<PriorityLog, Long> {
    List<PriorityLog> findByDeliveryItemOrderByChangedAtAsc(DeliveryItem deliveryItem);
}