package com.jkuat.maildelivery.service;

import com.jkuat.maildelivery.model.CustodyTransfer;
import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.repository.CustodyTransferRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CustodyTransferService {

    private final CustodyTransferRepository custodyTransferRepository;
    private final DeliveryItemService deliveryItemService;
    private final AuditLogService auditLogService;

    public CustodyTransfer logTransfer(String deliveryId, User transferredBy,
                                        String courierName, User courierUser, String courierContact,
                                        String waybillNumber, String notes) {

        DeliveryItem item = deliveryItemService.getById(deliveryId);

        CustodyTransfer transfer = new CustodyTransfer();
        transfer.setCourierUser(courierUser);
        transfer.setDeliveryItem(item);
        transfer.setTransferredBy(transferredBy);
        transfer.setCourierName(courierName);
        transfer.setCourierContact(courierContact);
        transfer.setWaybillNumber(waybillNumber);
        transfer.setNotes(notes);
        custodyTransferRepository.save(transfer);

        // Update status to IN_TRANSIT — this logs its own audit entry
        DeliveryItem saved = deliveryItemService.updateStatus(
                deliveryId, DeliveryItem.DeliveryStatus.IN_TRANSIT, transferredBy);

        // Log the custody handover details as a separate, descriptive audit entry
        boolean isInternalDriver = courierName.contains("ID:");
        String auditMessage = isInternalDriver
                ? "Custody handed to JKUAT driver: " + courierName
                  + " | Contact: " + courierContact
                  + (notes != null && !notes.isBlank() ? " | Notes: " + notes : "")
                : "Custody handed to courier: " + courierName
                  + " | Contact: " + courierContact
                  + (waybillNumber != null && !waybillNumber.isBlank()
                        ? " | Waybill: " + waybillNumber : "")
                  + (notes != null && !notes.isBlank() ? " | Notes: " + notes : "");

        auditLogService.logEvent(saved, auditMessage, transferredBy);

        return transfer;
    }

    public List<CustodyTransfer> getTransfersByDelivery(String deliveryId) {
        DeliveryItem item = deliveryItemService.getById(deliveryId);
        return custodyTransferRepository.findByDeliveryItem(item);
    }
}
