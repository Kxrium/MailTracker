package com.jkuat.maildelivery.controller;

import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.service.DeliveryItemService;
import com.jkuat.maildelivery.service.EmailService;
import com.jkuat.maildelivery.service.SmsService;
import com.jkuat.maildelivery.service.UserService;
import com.jkuat.maildelivery.service.AuditLogService;
import com.jkuat.maildelivery.repository.DeliveryItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;

@Controller
@RequiredArgsConstructor
@RequestMapping("/uncollected")
public class UncollectedActionController {

    private final DeliveryItemService deliveryItemService;
    private final DeliveryItemRepository deliveryItemRepository;
    private final UserService userService;
    private final SmsService smsService;
    private final EmailService emailService;
    private final AuditLogService auditLogService;

    // ── RETURN TO SENDER ─────────────────────────────────────────────
    @PostMapping("/return-to-sender")
    public String returnToSender(
            @RequestParam String deliveryId,
            @RequestParam(required = false, defaultValue = "5") int month,
            @RequestParam(required = false) Integer year,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            User staff = userService.findByEmail(authentication.getName())
                    .orElseThrow(() -> new RuntimeException("User not found"));

            if (staff.getRole() != User.Role.REGISTRY_STAFF) {
                throw new RuntimeException(
                    "Only Registry Staff can perform this action.");
            }

            DeliveryItem item = deliveryItemService.getById(deliveryId);

            if (item.getCurrentStatus() != DeliveryItem.DeliveryStatus.UNCOLLECTED) {
                throw new RuntimeException(
                    "Package " + deliveryId + " is not in UNCOLLECTED status.");
            }

            // Update status to RETURNED_TO_SENDER
            item.setCurrentStatus(DeliveryItem.DeliveryStatus.RETURNED_TO_SENDER);
            item.setLastStatusUpdatedAt(LocalDateTime.now());
            deliveryItemRepository.save(item);

            auditLogService.logEvent(item,
                    "Package returned to sender by Registry Staff"
                    + " | Action by: " + staff.getFullName(),
                    staff);

            // SMS to sender
            if (item.getSenderPhone() != null && !item.getSenderPhone().isBlank()) {
                smsService.sendSms(item.getSenderPhone(),
                    "Dear " + item.getSenderName() + ", your package ("
                    + deliveryId + ") was not collected by the recipient and has been"
                    + " returned to sender. Please contact 0709715815 to arrange collection.");
            }

            // SMS to recipient
            smsService.sendSms(item.getRecipient().getPhoneNumber(),
                "Dear " + item.getRecipient().getFullName() + ", package ("
                + deliveryId + ") was not collected and has been returned to the sender."
                + " Contact 0709715815 if you believe this is an error.");

            // Emails to both
            emailService.sendReturnedToSenderEmails(item, staff);

            redirectAttributes.addFlashAttribute("success",
                "Package " + deliveryId
                + " has been marked as returned to sender. "
                + "Both parties have been notified.");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }

        int y = (year != null) ? year : LocalDateTime.now().getYear();
        return "redirect:/reports?packageId=" + deliveryId
               + "&month=" + month + "&year=" + y;
    }

    // ── EXTEND HOLD ──────────────────────────────────────────────────
    @PostMapping("/extend-hold")
    public String extendHold(
            @RequestParam String deliveryId,
            @RequestParam(required = false, defaultValue = "5") int month,
            @RequestParam(required = false) Integer year,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            User staff = userService.findByEmail(authentication.getName())
                    .orElseThrow(() -> new RuntimeException("User not found"));

            if (staff.getRole() != User.Role.REGISTRY_STAFF) {
                throw new RuntimeException(
                    "Only Registry Staff can perform this action.");
            }

            DeliveryItem item = deliveryItemService.getById(deliveryId);

            if (item.getCurrentStatus() != DeliveryItem.DeliveryStatus.UNCOLLECTED) {
                throw new RuntimeException(
                    "Package " + deliveryId + " is not in UNCOLLECTED status.");
            }

            // Reset status back to DELIVERED and reset the clock
            item.setCurrentStatus(DeliveryItem.DeliveryStatus.DELIVERED);
            item.setLastStatusUpdatedAt(LocalDateTime.now());
            deliveryItemRepository.save(item);

            auditLogService.logEvent(item,
                    "Hold extended by 5 days — status reset to DELIVERED"
                    + " | Action by: " + staff.getFullName(),
                    staff);

            // Notify recipient
            smsService.sendSms(item.getRecipient().getPhoneNumber(),
                "Dear " + item.getRecipient().getFullName()
                + ", you have been granted an additional 5 days to collect"
                + " your package (" + deliveryId + ") at "
                + item.getDestination()
                + ". Please collect it as soon as possible."
                + " Call 0709715815 for help.");

            emailService.sendExtendHoldEmail(item);

            redirectAttributes.addFlashAttribute("success",
                "Hold extended for package " + deliveryId
                + ". Recipient has been notified and has 5 more days to collect.");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }

        int y = (year != null) ? year : LocalDateTime.now().getYear();
        return "redirect:/reports?packageId=" + deliveryId
               + "&month=" + month + "&year=" + y;
    }
}