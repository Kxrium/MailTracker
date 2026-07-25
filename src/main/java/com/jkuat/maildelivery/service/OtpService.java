package com.jkuat.maildelivery.service;

import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.OtpVerification;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.repository.OtpVerificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Slf4j
@Service
@RequiredArgsConstructor
public class OtpService {

    private final OtpVerificationRepository otpVerificationRepository;
    private final DeliveryItemService deliveryItemService;
    private final AuditLogService auditLogService;
    private final SmsService smsService;
    private final EmailService emailService; // ADD THIS


    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss");

    public OtpVerification generateAndSendOtp(String deliveryId, User triggeredBy) {
        DeliveryItem item = deliveryItemService.getById(deliveryId);
        User packageRecipient = item.getRecipient();

        // Invalidate any existing active OTP — unchanged
        otpVerificationRepository
            .findByDeliveryItemAndStatus(item, OtpVerification.OtpStatus.ACTIVE)
            .ifPresent(existing -> {
                existing.setStatus(OtpVerification.OtpStatus.EXPIRED);
                otpVerificationRepository.save(existing);
            });

        String otpCode = String.format("%06d", new SecureRandom().nextInt(1000000));
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(10);

        OtpVerification otp = new OtpVerification();
        otp.setDeliveryItem(item);
        otp.setRecipient(packageRecipient);
        otp.setOtpCode(otpCode);
        otp.setStatus(OtpVerification.OtpStatus.ACTIVE);
        OtpVerification saved = otpVerificationRepository.save(otp);

        // ── DUAL SEND (SMS & EMAIL) ──────────────────────
        boolean smsSent = false;
        boolean emailSent = false;

        String phone = packageRecipient.getPhoneNumber();
        try {
            if (phone != null && !phone.isBlank()) {
                String smsMessage = "Your JKUAT Mail Delivery OTP for item "
                        + deliveryId + " is: " + otpCode
                        + ". Valid until " + expiresAt.format(FMT) + ".";
                smsService.sendSms(phone, smsMessage);
                smsSent = true;
                log.info("OTP sent via SMS for delivery {}", deliveryId);
            }
        } catch (Exception smsEx) {
            log.warn("SMS failed for delivery {}: {}", deliveryId, smsEx.getMessage());
        }

        String email = packageRecipient.getEmail();
        try {
            if (email != null && !email.isBlank()) {
                emailSent = emailService.sendOtpEmail(
                        email,
                        otpCode,
                        deliveryId,
                        expiresAt.format(FMT));
                if (emailSent) {
                    log.info("OTP sent via Email for delivery {}", deliveryId);
                }
            }
        } catch (Exception emailEx) {
            log.warn("Email failed for delivery {}: {}", deliveryId, emailEx.getMessage());
        }

        if (!smsSent && !emailSent) {
            throw new RuntimeException("OTP delivery failed. SMS and Email are both unavailable or invalid.");
        }

        String deliveryChannel = (smsSent && emailSent) ? "SMS & Email" : (smsSent ? "SMS" : "Email");
        saved.setDeliveryChannel(deliveryChannel);
        otpVerificationRepository.save(saved);

        auditLogService.logEvent(item,
                "OTP sent to recipient: " + packageRecipient.getFullName()
                + " via " + deliveryChannel
                + " | Expires: " + expiresAt.format(FMT)
                + " | Sent by: " + triggeredBy.getFullName()
                + " [" + triggeredBy.getRole().name().replace("_", " ") + "]",
                triggeredBy);

        return saved;
    }

   public boolean verifyOtp(String deliveryId, String enteredOtp, User verifiedBy, String recipientIdNumber) {
    DeliveryItem item = deliveryItemService.getById(deliveryId);

    OtpVerification otp = otpVerificationRepository
        .findByDeliveryItemAndStatus(item, OtpVerification.OtpStatus.ACTIVE)
        .orElseThrow(() -> new RuntimeException(
            "No active OTP found for this delivery. Please send a new OTP first."));

    if (LocalDateTime.now().isAfter(otp.getExpiresAt())) {
        otp.setStatus(OtpVerification.OtpStatus.EXPIRED);
        otpVerificationRepository.save(otp);
        throw new RuntimeException("OTP has expired. Please request a new one.");
    }

    if (!otp.getOtpCode().equals(enteredOtp)) {
        throw new RuntimeException("Invalid OTP. Please try again.");
    }

    otp.setStatus(OtpVerification.OtpStatus.USED);
    otpVerificationRepository.save(otp);

    deliveryItemService.markVerifiedByOtp(deliveryId, verifiedBy);

    String collectedAt = LocalDateTime.now().format(FMT);
    String idInfo = (recipientIdNumber != null && !recipientIdNumber.isBlank())
            ? " | Recipient ID presented: " + recipientIdNumber
            : " | Recipient ID: not captured";

    auditLogService.logEvent(item,
            "Package collected and receipt confirmed via OTP"
            + " | Recipient: " + otp.getRecipient().getFullName()
            + idInfo
            + " | Verified by: " + verifiedBy.getFullName()
            + " [" + verifiedBy.getRole().name().replace("_", " ") + "]"
            + " | Collected at: " + collectedAt,
            verifiedBy);

    return true;
}
}