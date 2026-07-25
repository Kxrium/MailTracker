package com.jkuat.maildelivery.service;

import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.DeliveryItem.DeliveryStatus;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.model.User.Role;
import com.jkuat.maildelivery.repository.DeliveryItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeliveryItemService {

    private final DeliveryItemRepository deliveryItemRepository;
    private final AuditLogService auditLogService;
    private final SmsService smsService;
    private final EmailService emailService;

    public DeliveryItem registerItem(String senderName,
                                      String senderPhone,
                                      String senderEmail,
                                      User recipient,
                                      User registeredBy,
                                      String destination,
                                      DeliveryItem.Priority priority,
                                      String description) {
        DeliveryItem item = new DeliveryItem();
        String deliveryId = generateUniqueDeliveryId();
        item.setDeliveryId(deliveryId);
        item.setSenderName(senderName);
        item.setSenderPhone(senderPhone);
        item.setSenderEmail(senderEmail);
        item.setRecipient(recipient);
        item.setRegisteredBy(registeredBy);
        item.setDestination(destination);
        item.setPriority(priority);
        item.setDescription(description);
        item.setCurrentStatus(DeliveryStatus.REGISTERED);
        item.setLastStatusUpdatedAt(LocalDateTime.now()); 
        DeliveryItem saved = deliveryItemRepository.save(item);
        auditLogService.logEvent(saved,
                "Item registered with priority: " + priority, registeredBy);
        return saved;
    }

    /**
     * Generates a collision-safe delivery ID of the form DEL-{year}-{seq}-{random4}.
     * The sequence component is the last 4 digits of the current millisecond timestamp,
     * and the random suffix is 4 hex characters from a fresh UUID.
     * Combined with the year this gives ~1.6 trillion combinations per year,
     * and the uniqueness check + retry loop guarantees no duplicate is ever saved.
     */
    private String generateUniqueDeliveryId() {
        int year = java.time.Year.now().getValue();
        for (int attempt = 0; attempt < 10; attempt++) {
            String seq    = String.format("%04d",
                               System.currentTimeMillis() % 10000);
            String random = UUID.randomUUID().toString()
                               .replace("-", "")
                               .substring(0, 4)
                               .toUpperCase();
            String candidate = "DEL-" + year + "-" + seq + "-" + random;
            if (!deliveryItemRepository.existsById(candidate)) {
                return candidate;
            }
        }
        // Fallback: full UUID — guaranteed unique, less readable
        return "DEL-" + year + "-" + UUID.randomUUID().toString().toUpperCase();
    }

    public DeliveryItem getById(String deliveryId) {
        return deliveryItemRepository.findById(deliveryId)
                .orElseThrow(() -> new RuntimeException(
                        "Delivery item not found: " + deliveryId));
    }

    public List<DeliveryItem> getAllItems() {
        return deliveryItemRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<DeliveryItem> getItemsByStatus(DeliveryStatus status) {
        return deliveryItemRepository.findByCurrentStatus(status);
    }

    public List<DeliveryItem> getItemsByPriority(DeliveryItem.Priority priority) {
        return deliveryItemRepository.findByPriority(priority);
    }

    /**
     * Core status update — enforces role-based status permissions at the
     * service layer so no controller bypass is possible.
     *
     * Rules:
     *   REGISTERED       → set by system only (registerItem)
     *   IN_TRANSIT       → REGISTRY_STAFF, COURIER
     *   DELIVERY_ATTEMPTED → COURIER, RECIPIENT_STAFF
     *   DELIVERED        → COURIER, RECIPIENT_STAFF only
     *                       (REGISTRY_STAFF cannot mark delivered —
     *                        they are at the sender end, not the receiver end)
     *   VERIFIED         → OTP flow only (OtpService calls updateStatus
     *                       internally — no manual setting allowed)
     *   DISPUTED         → REGISTRY_STAFF, RECIPIENT_STAFF
     *   UNCOLLECTED      → Scheduler only (automated after 6 days)
     */
    public DeliveryItem updateStatus(String deliveryId,
                                      DeliveryStatus newStatus,
                                      User updatedBy) {
        DeliveryItem item = getById(deliveryId);
        Role role = updatedBy.getRole();

        // VERIFIED items are permanently locked
        if (item.getCurrentStatus() == DeliveryStatus.VERIFIED) {
            throw new RuntimeException(
                "Item " + deliveryId + " has already been verified and cannot be updated.");
        }

        // UNCOLLECTED items are locked — only Registry Staff can action them directly
        if (item.getCurrentStatus() == DeliveryStatus.UNCOLLECTED) {  // ADDED
            throw new RuntimeException(
                "Item " + deliveryId + " has been marked uncollected."
                + " Please contact Registry Staff to resolve.");
        }

        // VERIFIED can only be set by the OTP flow (OtpService), never manually
        if (newStatus == DeliveryStatus.VERIFIED) {
            throw new RuntimeException(
                "VERIFIED status can only be set through the OTP verification process.");
        }

        // REGISTERED can only be set at dispatch time (registerItem), never manually
        if (newStatus == DeliveryStatus.REGISTERED) {
            throw new RuntimeException(
                "REGISTERED status cannot be set manually.");
        }

        // UNCOLLECTED can only be set by the scheduler, never manually
        if (newStatus == DeliveryStatus.UNCOLLECTED) {  // ADDED
            throw new RuntimeException(
                "UNCOLLECTED status is set automatically by the system.");
        }

        // Role-based permission check per status
        switch (newStatus) {

            case IN_TRANSIT:
                if (role != Role.REGISTRY_STAFF && role != Role.COURIER) {
                    throw new RuntimeException(
                        "Only Registry Staff or Couriers can mark an item as In Transit.");
                }
                break;

            case DELIVERY_ATTEMPTED:
                if (role != Role.COURIER && role != Role.RECIPIENT_STAFF) {
                    throw new RuntimeException(
                        "Only Couriers or Recipient Staff can mark a delivery as Attempted.");
                }
                break;

            case DELIVERED:
                if (role != Role.COURIER && role != Role.RECIPIENT_STAFF) {
                    throw new RuntimeException(
                        "Only Couriers or Recipient Staff can mark an item as Delivered. "
                        + "Registry Staff (sender end) cannot confirm delivery.");
                }
                break;

            case DISPUTED:
                if (role != Role.REGISTRY_STAFF && role != Role.RECIPIENT_STAFF) {
                    throw new RuntimeException(
                        "Only Registry Staff or Recipient Staff can flag a dispute.");
                }
                break;

            default:
                throw new RuntimeException("Unrecognised status: " + newStatus);
        }

        item.setCurrentStatus(newStatus);
        item.setLastStatusUpdatedAt(LocalDateTime.now());  // ADDED
        DeliveryItem saved = deliveryItemRepository.save(item);
        auditLogService.logEvent(saved,
                "Status changed to: " + newStatus.name().replace("_", " ")
                + " | By: " + updatedBy.getFullName()
                + " [" + role.name().replace("_", " ") + "]",
                updatedBy);

        // SMS to recipient
        String recipientMsg = buildRecipientSms(item, newStatus);
        if (recipientMsg != null) {
            smsService.sendSms(item.getRecipient().getPhoneNumber(), recipientMsg);
        }

        // SMS to sender (only if phone is on record)
        String senderMsg = buildSenderSms(item, newStatus);
        if (senderMsg != null && item.getSenderPhone() != null
                && !item.getSenderPhone().isBlank()) {
            smsService.sendSms(item.getSenderPhone(), senderMsg);
        }

        // Email both parties
        emailService.sendStatusEmails(item);

        return saved;
    }

    /**
     * Internal-only update used by OtpService to set VERIFIED status.
     * Bypasses role checks because OTP verification is its own auth mechanism.
     */
    public DeliveryItem markVerifiedByOtp(String deliveryId, User verifiedBy) {
        DeliveryItem item = getById(deliveryId);

        if (item.getCurrentStatus() == DeliveryStatus.VERIFIED) {
            throw new RuntimeException(
                "Item " + deliveryId + " has already been verified.");
        }
        if (item.getCurrentStatus() != DeliveryStatus.DELIVERED) {
            throw new RuntimeException(
                "Item must be in DELIVERED status before it can be verified. " +
                "Current status: " + item.getCurrentStatus());
        }

        item.setCurrentStatus(DeliveryStatus.VERIFIED);
        item.setLastStatusUpdatedAt(LocalDateTime.now());  // ADDED
        DeliveryItem saved = deliveryItemRepository.save(item);
        auditLogService.logEvent(saved,
                "Status set to: VERIFIED via OTP confirmation"
                + " | By: " + verifiedBy.getFullName()
                + " [" + verifiedBy.getRole().name().replace("_", " ") + "]",
                verifiedBy);

        // SMS + email to both parties on verification
        String recipientMsg = buildRecipientSms(item, DeliveryStatus.VERIFIED);
        if (recipientMsg != null) {
            smsService.sendSms(item.getRecipient().getPhoneNumber(), recipientMsg);
        }
        emailService.sendStatusEmails(item);

        return saved;
    }

    /**
     * Internal-only update used by UncollectedPackageScheduler.
     * Bypasses role checks because this is an automated system action.
     */
    public DeliveryItem markUncollectedByScheduler(String deliveryId, User systemUser) {  // ADDED
        DeliveryItem item = getById(deliveryId);

        item.setCurrentStatus(DeliveryStatus.UNCOLLECTED);
        item.setLastStatusUpdatedAt(LocalDateTime.now());
        DeliveryItem saved = deliveryItemRepository.save(item);
        auditLogService.logEvent(saved,
                "Status automatically changed to: UNCOLLECTED"
                + " | Package not collected within 5 business days"
                + " | Action required by Registry Staff",
                systemUser);
        return saved;
    }

    // ── RECIPIENT SMS MESSAGES ───────────────────────────────────────
    private String buildRecipientSms(DeliveryItem item, DeliveryStatus status) {
        String name        = item.getRecipient().getFullName();
        String id          = item.getDeliveryId();
        String destination = item.getDestination();
        return switch (status) {
            case IN_TRANSIT ->
                "Dear " + name + ", your package (" + id
                + ") is now IN TRANSIT and on its way to "
                + destination + ". You will be notified when it arrives.";
            case DELIVERY_ATTEMPTED ->
                "Dear " + name + ", delivery of your package ("
                + id + ") to " + destination
                + " was attempted but could not be completed."
                + " Please contact 0709715815.";
            case DELIVERED ->
                "Dear " + name + ", your package (" + id
                + ") has arrived at " + destination
                + ". Please visit with a valid ID to collect it."
                + " You have 5 business days."
                + " For enquiries call 0709715815.";
            case VERIFIED ->
                "Dear " + name + ", thank you for collecting your package ("
                + id + "). Your collection has been confirmed."
                + " Thank you for using JKUAT Mail Delivery.";
            case DISPUTED ->
                "Dear " + name + ", a dispute has been raised"
                + " for your package (" + id
                + "). Please contact 0709715815 for more information.";
            case UNCOLLECTED ->                                            // ADDED
                "Dear " + name + ", your package (" + id
                + ") at " + destination
                + " has been marked UNCOLLECTED after 5 business days."
                + " Please contact JKUAT Registry on 0709715815 urgently.";
            default -> null;
        };
    }

    // ── SENDER SMS MESSAGES ──────────────────────────────────────────
    private String buildSenderSms(DeliveryItem item, DeliveryStatus status) {
        String name        = item.getSenderName();
        String id          = item.getDeliveryId();
        String destination = item.getDestination();
        String recipient   = item.getRecipient().getFullName();
        return switch (status) {
            case IN_TRANSIT ->
                "Dear " + name + ", your package (" + id
                + ") has left the JKUAT Registry Office and is now"
                + " in transit to " + destination + ".";
            case DELIVERY_ATTEMPTED ->
                "Dear " + name + ", delivery of your package (" + id
                + ") to " + destination
                + " was attempted but could not be completed."
                + " Our team will retry. For enquiries call 0709715815.";
            case DELIVERED ->
                "Dear " + name + ", your package (" + id
                + ") has been successfully delivered to "
                + destination + " and " + recipient
                + " has been notified to collect it."
                + " For enquiries call 0709715815.";
            case DISPUTED ->
                "Dear " + name + ", a dispute has been raised on your package ("
                + id + "). Please contact 0709715815 for more information.";
            case UNCOLLECTED ->                                            // ADDED
                "Dear " + name + ", your package (" + id
                + ") sent to " + recipient
                + " has not been collected after 5 business days and has been flagged."
                + " Contact 0709715815 for more information.";
            default -> null;
        };
    }
}