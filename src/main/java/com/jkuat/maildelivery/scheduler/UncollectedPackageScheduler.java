package com.jkuat.maildelivery.scheduler;

import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.DeliveryItem.DeliveryStatus;
import com.jkuat.maildelivery.repository.DeliveryItemRepository;
import com.jkuat.maildelivery.service.AuditLogService;
import com.jkuat.maildelivery.service.EmailService;
import com.jkuat.maildelivery.service.SmsService;
import com.jkuat.maildelivery.service.UserService;
import com.jkuat.maildelivery.model.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class UncollectedPackageScheduler {

    private final DeliveryItemRepository deliveryItemRepository;
    private final EmailService emailService;
    private final SmsService smsService;
    private final AuditLogService auditLogService;
    private final UserService userService;

    // TEMPORARY — change back to "0 0 8 * * *" after testing


    /**
     * Runs every day at 8:00 AM.
     * Checks all DELIVERED packages and takes action based on how
     * many days have passed since the last status update.
     */
    @Scheduled(cron = "0 * * * * *")
    public void checkUncollectedPackages() {
        log.info("Running uncollected package check...");

        List<DeliveryItem> deliveredItems = deliveryItemRepository
                .findByCurrentStatus(DeliveryStatus.DELIVERED);

        LocalDateTime now = LocalDateTime.now();

        for (DeliveryItem item : deliveredItems) {
            LocalDateTime lastUpdate = item.getLastStatusUpdatedAt() != null ? item.getLastStatusUpdatedAt() : item.getCreatedAt();
            if (lastUpdate == null) continue;
            long daysSinceDelivery = ChronoUnit.DAYS.between(lastUpdate, now);

            String recipientName  = item.getRecipient().getFullName();
            String recipientPhone = item.getRecipient().getPhoneNumber();
            String recipientEmail = item.getRecipient().getEmail();
            String id             = item.getDeliveryId();
            String destination    = item.getDestination();

            if (daysSinceDelivery == 4) {
                // Day 4 — 1-day warning to recipient
                log.info("Day 4 warning for {}", id);

                smsService.sendSms(recipientPhone,
                    "Dear " + recipientName + ", your package (" + id
                    + ") at " + destination
                    + " must be collected by TOMORROW."
                    + " Please bring a valid ID. Call 0709715815 for help.");

                emailService.sendUncollectedWarning(item, 1);

            } else if (daysSinceDelivery == 5) {
                // Day 5 — Final reminder to recipient + alert to Registry Staff
                log.info("Day 5 final reminder for {}", id);

                smsService.sendSms(recipientPhone,
                    "Dear " + recipientName + ", this is your FINAL REMINDER."
                    + " Your package (" + id + ") at " + destination
                    + " has not been collected. Please collect TODAY."
                    + " Call 0709715815 immediately.");

                emailService.sendUncollectedWarning(item, 0);
                emailService.sendRegistryStaffUncollectedAlert(item,
                        daysSinceDelivery,
                        getRegistryStaffEmails());

            } else if (daysSinceDelivery >= 6) {
                // Day 6+ — Mark UNCOLLECTED, notify all parties
                log.info("Marking {} as UNCOLLECTED ({} days)", id, daysSinceDelivery);

                item.setCurrentStatus(DeliveryStatus.UNCOLLECTED);
                item.setLastStatusUpdatedAt(now);
                deliveryItemRepository.save(item);

                // Find a system/scheduler user to log the audit event
                User systemUser = userService.getSystemUser();
                auditLogService.logEvent(item,
                        "Status automatically changed to: UNCOLLECTED"
                        + " | Package not collected after " + daysSinceDelivery
                        + " days | Action required by Registry Staff",
                        systemUser);

                // SMS to recipient
                smsService.sendSms(recipientPhone,
                    "Dear " + recipientName + ", your package (" + id
                    + ") has been marked UNCOLLECTED after 6 days."
                    + " Please contact JKUAT Registry on 0709715815 urgently.");

                // SMS to sender if phone is available
                if (item.getSenderPhone() != null && !item.getSenderPhone().isBlank()) {
                    smsService.sendSms(item.getSenderPhone(),
                        "Dear " + item.getSenderName() + ", your package (" + id
                        + ") sent to " + recipientName
                        + " has not been collected after 6 days and has been flagged."
                        + " Contact 0709715815 for more information.");
                }

                // Email all parties
                emailService.sendUncollectedFlagged(item);
                emailService.sendRegistryStaffUncollectedAlert(item,
                        daysSinceDelivery,
                        getRegistryStaffEmails());
            }
        }

        log.info("Uncollected package check complete.");
    }

    private List<String> getRegistryStaffEmails() {
        return userService.getAllUsers().stream()
                .filter(u -> u.getRole() == User.Role.REGISTRY_STAFF)
                .map(User::getEmail)
                .filter(e -> e != null && !e.isBlank())
                .toList();
    }
}