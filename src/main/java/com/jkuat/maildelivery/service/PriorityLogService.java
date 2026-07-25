package com.jkuat.maildelivery.service;

import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.PriorityLog;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.repository.DeliveryItemRepository;
import com.jkuat.maildelivery.repository.PriorityLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PriorityLogService {

    private final PriorityLogRepository priorityLogRepository;
    private final DeliveryItemRepository deliveryItemRepository;
    private final AuditLogService auditLogService;

    public PriorityLog updatePriority(String deliveryId, 
                                       DeliveryItem.Priority newPriority,
                                       User changedBy, String reason) {
        DeliveryItem item = deliveryItemRepository.findById(deliveryId)
                .orElseThrow(() -> new RuntimeException("Delivery item not found: " + deliveryId));
        DeliveryItem.Priority previousPriority = item.getPriority();
        if (previousPriority == newPriority) {
            throw new RuntimeException("New priority is the same as current priority");
        }
        item.setPriority(newPriority);
        deliveryItemRepository.save(item);
        PriorityLog log = new PriorityLog();
        log.setDeliveryItem(item);
        log.setPreviousPriority(previousPriority);
        log.setNewPriority(newPriority);
        log.setChangedBy(changedBy);
        log.setReason(reason);
        PriorityLog saved = priorityLogRepository.save(log);
        auditLogService.logEvent(item, 
                "Priority changed from " + previousPriority + " to " + newPriority 
                + ". Reason: " + reason, changedBy);
        return saved;
    }

    public List<PriorityLog> getPriorityLogs(String deliveryId) {
        DeliveryItem item = deliveryItemRepository.findById(deliveryId)
                .orElseThrow(() -> new RuntimeException("Delivery item not found: " + deliveryId));
        return priorityLogRepository.findByDeliveryItemOrderByChangedAtAsc(item);
    }
}