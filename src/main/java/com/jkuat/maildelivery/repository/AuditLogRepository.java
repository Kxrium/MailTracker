package com.jkuat.maildelivery.repository;

import com.jkuat.maildelivery.model.AuditLog;
import com.jkuat.maildelivery.model.DeliveryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    List<AuditLog> findByDeliveryItemOrderByEventTimestampAsc(DeliveryItem deliveryItem);
}