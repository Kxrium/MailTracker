package com.jkuat.maildelivery.repository;

import com.jkuat.maildelivery.model.DeliveryStatusUpdate;
import com.jkuat.maildelivery.model.DeliveryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface DeliveryStatusUpdateRepository extends JpaRepository<DeliveryStatusUpdate, Long> {
    List<DeliveryStatusUpdate> findByDeliveryItemOrderByTimestampAsc(DeliveryItem deliveryItem);
}