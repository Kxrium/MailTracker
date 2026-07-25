package com.jkuat.maildelivery.service;

import com.jkuat.maildelivery.model.AuditLog;
import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public void logEvent(DeliveryItem deliveryItem, String eventDescription, User performedBy) {
        AuditLog log = new AuditLog();
        log.setDeliveryItem(deliveryItem);
        log.setEventDescription(eventDescription);
        log.setPerformedBy(performedBy);
        auditLogRepository.save(log);
    }

    public List<AuditLog> getAuditTrail(DeliveryItem deliveryItem) {
        return auditLogRepository.findByDeliveryItemOrderByEventTimestampAsc(deliveryItem);
    }
}