package com.jkuat.maildelivery.service;

import com.jkuat.maildelivery.model.Dispute;
import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.repository.DisputeRepository;
import com.jkuat.maildelivery.repository.DeliveryItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class DisputeService {

    private final DisputeRepository disputeRepository;
    private final DeliveryItemRepository deliveryItemRepository;
    private final DeliveryItemService deliveryItemService;
    private final AuditLogService auditLogService;

    public Dispute flagDispute(String deliveryId, User raisedBy, String description) {
        DeliveryItem item = deliveryItemService.getById(deliveryId);
        Dispute dispute = new Dispute();
        dispute.setDeliveryItem(item);
        dispute.setRaisedBy(raisedBy);
        dispute.setDescription(description);
        dispute.setStatus(Dispute.DisputeStatus.OPEN);
        Dispute saved = disputeRepository.save(dispute);
        deliveryItemService.updateStatus(deliveryId,
                DeliveryItem.DeliveryStatus.DISPUTED, raisedBy);
        auditLogService.logEvent(item, "Dispute flagged: " + description, raisedBy);
        return saved;
    }

    public Dispute resolveDispute(Long disputeId, User resolvedBy) {
        Dispute dispute = disputeRepository.findById(disputeId)
                .orElseThrow(() -> new RuntimeException("Dispute not found: " + disputeId));
        dispute.setStatus(Dispute.DisputeStatus.RESOLVED);
        dispute.setResolvedAt(LocalDateTime.now());
        Dispute saved = disputeRepository.save(dispute);

        // Restore the delivery item back to DELIVERED so the OTP
        // verification flow can continue normally after resolution.
        DeliveryItem item = dispute.getDeliveryItem();
        item.setCurrentStatus(DeliveryItem.DeliveryStatus.DELIVERED);
        item.setLastStatusUpdatedAt(LocalDateTime.now());
        deliveryItemRepository.save(item);

        auditLogService.logEvent(item,
                "Dispute resolved — item status restored to DELIVERED"
                + " | Resolved by: " + resolvedBy.getFullName()
                + " [" + resolvedBy.getRole().name().replace("_", " ") + "]",
                resolvedBy);
        return saved;
    }

    public List<Dispute> getOpenDisputes() {
        return disputeRepository.findByStatus(Dispute.DisputeStatus.OPEN);
    }

    /**
     * NEW — look up the dispute (if any) for a specific delivery item.
     * Used by the per-package report.
     */
    public Optional<Dispute> getDisputeForItem(DeliveryItem item) {
        return disputeRepository.findByDeliveryItem(item);
    }
}
