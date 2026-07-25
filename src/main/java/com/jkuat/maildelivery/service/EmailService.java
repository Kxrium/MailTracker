package com.jkuat.maildelivery.service;

import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    // ─── OTP ────────────────────────────────────────────────────────
    public boolean sendOtpEmail(String toEmail, String otpCode,
                                String deliveryId, String expiryTime) {
        return send(toEmail,
                "JKUAT Mail Delivery – OTP for " + deliveryId,
                buildOtpBody(otpCode, deliveryId, expiryTime));
    }

    // ─── STATUS NOTIFICATIONS ────────────────────────────────────────
    public void sendStatusEmails(DeliveryItem item) {
        String id             = item.getDeliveryId();
        String destination    = item.getDestination();
        String recipientName  = item.getRecipient().getFullName();
        String recipientEmail = item.getRecipient().getEmail();
        String senderName     = item.getSenderName();
        String senderEmail    = item.getSenderEmail();

        switch (item.getCurrentStatus()) {

            case IN_TRANSIT -> {
                if (senderEmail != null && !senderEmail.isBlank()) {
                    send(senderEmail,
                            "Your package " + id + " is now in transit",
                            buildSenderInTransitBody(senderName, id, destination, recipientName));
                }
                if (recipientEmail != null && !recipientEmail.isBlank()) {
                    send(recipientEmail,
                            "Package " + id + " is on its way to you",
                            buildRecipientInTransitBody(recipientName, id, destination));
                }
            }

            case DELIVERY_ATTEMPTED -> {
                if (senderEmail != null && !senderEmail.isBlank()) {
                    send(senderEmail,
                            "Delivery attempted for package " + id,
                            buildSenderAttemptedBody(senderName, id, destination, recipientName));
                }
                if (recipientEmail != null && !recipientEmail.isBlank()) {
                    send(recipientEmail,
                            "Delivery attempted for package " + id,
                            buildRecipientAttemptedBody(recipientName, id, destination));
                }
            }

            case DELIVERED -> {
                if (senderEmail != null && !senderEmail.isBlank()) {
                    send(senderEmail,
                            "Your package " + id + " has been delivered",
                            buildSenderDeliveredBody(senderName, id, destination, recipientName));
                }
                if (recipientEmail != null && !recipientEmail.isBlank()) {
                    send(recipientEmail,
                            "Package " + id + " is ready for collection",
                            buildRecipientDeliveredBody(recipientName, id, destination));
                }
            }

            case VERIFIED -> {
                if (senderEmail != null && !senderEmail.isBlank()) {
                    send(senderEmail,
                            "Package " + id + " collected and verified",
                            buildSenderVerifiedBody(senderName, id, recipientName));
                }
                if (recipientEmail != null && !recipientEmail.isBlank()) {
                    send(recipientEmail,
                            "Your collection of package " + id + " is confirmed",
                            buildRecipientVerifiedBody(recipientName, id));
                }
            }

            case DISPUTED -> {
                if (senderEmail != null && !senderEmail.isBlank()) {
                    send(senderEmail,
                            "Dispute raised on package " + id,
                            buildDisputeBody(senderName, id, "sender"));
                }
                if (recipientEmail != null && !recipientEmail.isBlank()) {
                    send(recipientEmail,
                            "Dispute raised on package " + id,
                            buildDisputeBody(recipientName, id, "recipient"));
                }
            }

            default -> { /* REGISTERED / UNCOLLECTED handled separately */ }
        }
    }

    // ─── UNCOLLECTED — WARNING (day 4 = daysLeft 1, day 5 = daysLeft 0) ──
    public void sendUncollectedWarning(DeliveryItem item, int daysLeft) {
        String name        = item.getRecipient().getFullName();
        String id          = item.getDeliveryId();
        String destination = item.getDestination();
        String urgency     = daysLeft == 1 ? "1 day" : "TODAY";
        String subject     = daysLeft == 1
                ? "Reminder: collect your package " + id + " by tomorrow"
                : "FINAL REMINDER: collect your package " + id + " today";

        send(item.getRecipient().getEmail(), subject,
                wrap("""
                    <p>Dear <strong>%s</strong>,</p>
                    <p>Your package <strong>%s</strong> at <strong>%s</strong>
                       has <span style="color:#dc2626;font-weight:bold;">%s left</span>
                       to be collected before it is flagged as uncollected.</p>
                    <p>Please visit the registry counter with a valid ID
                       as soon as possible.</p>
                    <p style="color:#6b7280;font-size:13px;">
                        For assistance call <strong>0709715815</strong>.
                    </p>
                    """.formatted(name, id, destination, urgency)));
    }

    // ─── UNCOLLECTED — FLAGGED (day 6+, both parties) ───────────────
    public void sendUncollectedFlagged(DeliveryItem item) {
        String id          = item.getDeliveryId();
        String destination = item.getDestination();
        String recipientName  = item.getRecipient().getFullName();
        String recipientEmail = item.getRecipient().getEmail();
        String senderName     = item.getSenderName();
        String senderEmail    = item.getSenderEmail();

        // Recipient
        if (recipientEmail != null && !recipientEmail.isBlank()) {
            send(recipientEmail,
                    "Your package " + id + " has been marked uncollected",
                    wrap("""
                        <p>Dear <strong>%s</strong>,</p>
                        <p>Your package <strong>%s</strong> at <strong>%s</strong>
                           has been marked
                           <span style="color:#dc2626;font-weight:bold;">UNCOLLECTED</span>
                           as it was not collected within 5 business days.</p>
                        <p>Please contact JKUAT Registry immediately on
                           <strong>0709715815</strong> to arrange collection
                           or discuss next steps.</p>
                        """.formatted(recipientName, id, destination)));
        }

        // Sender
        if (senderEmail != null && !senderEmail.isBlank()) {
            send(senderEmail,
                    "Package " + id + " was not collected by recipient",
                    wrap("""
                        <p>Dear <strong>%s</strong>,</p>
                        <p>Your package <strong>%s</strong> addressed to
                           <strong>%s</strong> at <strong>%s</strong>
                           has been marked
                           <span style="color:#dc2626;font-weight:bold;">UNCOLLECTED</span>
                           as it was not collected within 5 business days.</p>
                        <p>Please contact JKUAT Registry on <strong>0709715815</strong>
                           to discuss return, re-delivery, or disposal options.</p>
                        """.formatted(senderName, id, recipientName, destination)));
        }
    }

    // ─── UNCOLLECTED — REGISTRY STAFF ALERT ─────────────────────────
    public void sendRegistryStaffUncollectedAlert(DeliveryItem item,
                                                   long daysSince,
                                                   List<String> staffEmails) {
        String id          = item.getDeliveryId();
        String recipient   = item.getRecipient().getFullName();
        String destination = item.getDestination();
        String action      = daysSince >= 6
                ? "This package has been automatically marked <strong>UNCOLLECTED</strong>. Please take action."
                : "This package will be marked UNCOLLECTED tomorrow if not collected.";

        String body = wrap("""
                <p>Dear Registry Staff,</p>
                <p>The following package has <strong>not been collected</strong>
                   after <strong>%d days</strong>:</p>
                <table style="border-collapse:collapse;width:100%%;margin:12px 0;">
                    <tr>
                        <td style="padding:6px 10px;color:#6b7280;font-size:13px;
                                   border:1px solid #e5e7eb;">Delivery ID</td>
                        <td style="padding:6px 10px;font-weight:600;
                                   border:1px solid #e5e7eb;">%s</td>
                    </tr>
                    <tr style="background:#f9fafb;">
                        <td style="padding:6px 10px;color:#6b7280;font-size:13px;
                                   border:1px solid #e5e7eb;">Recipient</td>
                        <td style="padding:6px 10px;font-weight:600;
                                   border:1px solid #e5e7eb;">%s</td>
                    </tr>
                    <tr>
                        <td style="padding:6px 10px;color:#6b7280;font-size:13px;
                                   border:1px solid #e5e7eb;">Destination</td>
                        <td style="padding:6px 10px;font-weight:600;
                                   border:1px solid #e5e7eb;">%s</td>
                    </tr>
                    <tr style="background:#f9fafb;">
                        <td style="padding:6px 10px;color:#6b7280;font-size:13px;
                                   border:1px solid #e5e7eb;">Days since delivery</td>
                        <td style="padding:6px 10px;font-weight:600;color:#dc2626;
                                   border:1px solid #e5e7eb;">%d days</td>
                    </tr>
                </table>
                <p>%s</p>
                """.formatted(daysSince, id, recipient, destination, daysSince, action));

        for (String email : staffEmails) {
            send(email, "Action required: uncollected package " + id, body);
        }
    }

    // ─── PRIVATE SEND HELPER ────────────────────────────────────────
    private boolean send(String to, String subject, String htmlBody) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
            mailSender.send(message);
            log.info("Email sent to {} — {}", to, subject);
            return true;
        } catch (Exception e) {
            log.error("Failed to send email to {}: {}", to, e.getMessage());
            return false;
        }
    }

    // ─── EMAIL BODY BUILDERS ────────────────────────────────────────

    private String buildOtpBody(String otpCode, String deliveryId, String expiryTime) {
        return wrap("""
            <p>Your One-Time Password (OTP) for collecting delivery
               <strong>%s</strong> is:</p>
            <div style="font-size:36px;font-weight:bold;letter-spacing:10px;
                        color:#1a56db;text-align:center;padding:20px;
                        background:#eff6ff;border-radius:8px;margin:20px 0;">
                %s
            </div>
            <p style="color:#E67E22;"><strong>This OTP expires at: %s</strong></p>
            <p style="color:#777;font-size:13px;">
                Please quote this code to the registry staff member at the
                collection counter. Do not share this code with anyone else.
            </p>
            """.formatted(deliveryId, otpCode, expiryTime));
    }

    // SENDER — IN_TRANSIT
    private String buildSenderInTransitBody(String senderName, String id,
                                             String destination, String recipientName) {
        return wrap("""
            <p>Dear <strong>%s</strong>,</p>
            <p>Your package <strong>%s</strong> has left the JKUAT Registry Office
               and is now <span style="color:#d97706;font-weight:bold;">in transit</span>
               to <strong>%s</strong>.</p>
            <p>It is being delivered to: <strong>%s</strong>.</p>
            <p>You will receive another notification once the package has been
               successfully delivered.</p>
            <p style="color:#6b7280;font-size:13px;">
                For enquiries call <strong>0709715815</strong>.
            </p>
            """.formatted(senderName, id, destination, recipientName));
    }

    // RECIPIENT — IN_TRANSIT
    private String buildRecipientInTransitBody(String recipientName, String id,
                                                String destination) {
        return wrap("""
            <p>Dear <strong>%s</strong>,</p>
            <p>Your package <strong>%s</strong> is now
               <span style="color:#d97706;font-weight:bold;">in transit</span>
               and on its way to <strong>%s</strong>.</p>
            <p>You will be notified as soon as it arrives and is ready for collection.</p>
            <p style="color:#6b7280;font-size:13px;">
                For enquiries call <strong>0709715815</strong>.
            </p>
            """.formatted(recipientName, id, destination));
    }

    // SENDER — DELIVERY_ATTEMPTED
    private String buildSenderAttemptedBody(String senderName, String id,
                                             String destination, String recipientName) {
        return wrap("""
            <p>Dear <strong>%s</strong>,</p>
            <p>Delivery of your package <strong>%s</strong> to
               <strong>%s</strong> was attempted but could not be completed.</p>
            <p>The recipient <strong>%s</strong> was unavailable or unreachable
               at the time of delivery.</p>
            <p>Our team will attempt re-delivery. If you have any concerns
               please contact us on <strong>0709715815</strong>.</p>
            """.formatted(senderName, id, destination, recipientName));
    }

    // RECIPIENT — DELIVERY_ATTEMPTED
    private String buildRecipientAttemptedBody(String recipientName, String id,
                                                String destination) {
        return wrap("""
            <p>Dear <strong>%s</strong>,</p>
            <p>Delivery of your package <strong>%s</strong> to
               <strong>%s</strong> was attempted but could not be completed.</p>
            <p>Please contact us on <strong>0709715815</strong> to arrange
               re-delivery or collection.</p>
            """.formatted(recipientName, id, destination));
    }
    // Return to sender — both parties
    public void sendReturnedToSenderEmails(DeliveryItem item, User actionBy) {
        String id          = item.getDeliveryId();
        String destination = item.getDestination();
        String senderName  = item.getSenderName();
        String senderEmail = item.getSenderEmail();
        String recipientName  = item.getRecipient().getFullName();
        String recipientEmail = item.getRecipient().getEmail();

        if (senderEmail != null && !senderEmail.isBlank()) {
            send(senderEmail,
                "Your package " + id + " has been returned to sender",
                wrap("""
                    <p>Dear <strong>%s</strong>,</p>
                    <p>Your package <strong>%s</strong> was not collected by
                       the recipient within the allowed period and has been
                       <span style="color:#ea580c;font-weight:bold;">
                       returned to sender</span>.</p>
                    <p>Please contact JKUAT Registry on
                       <strong>0709715815</strong> to arrange collection
                       of your package.</p>
                    <p style="color:#6b7280;font-size:13px;">
                        Action taken by: %s
                    </p>
                    """.formatted(senderName, id, actionBy.getFullName())));
        }

        if (recipientEmail != null && !recipientEmail.isBlank()) {
            send(recipientEmail,
                "Package " + id + " has been returned to sender",
                wrap("""
                    <p>Dear <strong>%s</strong>,</p>
                    <p>Package <strong>%s</strong> addressed to you at
                       <strong>%s</strong> was not collected within
                       the allowed period and has been
                       <span style="color:#ea580c;font-weight:bold;">
                       returned to the sender</span>.</p>
                    <p>If you believe this is an error please contact
                       JKUAT Registry on <strong>0709715815</strong>
                       immediately.</p>
                    """.formatted(recipientName, id, destination)));
        }
    }

    // Extend hold — recipient only
    public void sendExtendHoldEmail(DeliveryItem item) {
        String id             = item.getDeliveryId();
        String destination    = item.getDestination();
        String recipientName  = item.getRecipient().getFullName();
        String recipientEmail = item.getRecipient().getEmail();

        if (recipientEmail != null && !recipientEmail.isBlank()) {
            send(recipientEmail,
                "Your collection window for " + id + " has been extended",
                wrap("""
                    <p>Dear <strong>%s</strong>,</p>
                    <p>You have been granted an additional
                       <strong>5 business days</strong> to collect
                       your package <strong>%s</strong> at
                       <strong>%s</strong>.</p>
                    <p>Please collect it as soon as possible to avoid
                       it being returned to the sender.</p>
                    <p>Please bring a valid ID to the registry counter.</p>
                    <p style="color:#6b7280;font-size:13px;">
                        For assistance call <strong>0709715815</strong>.
                    </p>
                    """.formatted(recipientName, id, destination)));
        }
    }

    // SENDER — DELIVERED
    private String buildSenderDeliveredBody(String senderName, String id,
                                             String destination, String recipientName) {
        return wrap("""
            <p>Dear <strong>%s</strong>,</p>
            <p>Great news! Your package <strong>%s</strong> has been
               <span style="color:#059669;font-weight:bold;">successfully delivered</span>
               to <strong>%s</strong>.</p>
            <p>The recipient <strong>%s</strong> has been notified and has
               5 business days to collect it.</p>
            <p style="color:#6b7280;font-size:13px;">
                For enquiries call <strong>0709715815</strong>.
            </p>
            """.formatted(senderName, id, destination, recipientName));
    }

    // RECIPIENT — DELIVERED
    private String buildRecipientDeliveredBody(String recipientName, String id,
                                                String destination) {
        return wrap("""
            <p>Dear <strong>%s</strong>,</p>
            <p>Your package <strong>%s</strong> has arrived at
               <strong>%s</strong> and is
               <span style="color:#059669;font-weight:bold;">ready for collection</span>.</p>
            <p>Please visit the registry counter with a valid ID within
               <strong>5 business days</strong>.</p>
            <p>You will receive a separate OTP email when you go to collect —
               present it to the staff member at the counter.</p>
            <p style="color:#6b7280;font-size:13px;">
                For enquiries call <strong>0709715815</strong>.
            </p>
            """.formatted(recipientName, id, destination));
    }

    // SENDER — VERIFIED
    private String buildSenderVerifiedBody(String senderName, String id,
                                            String recipientName) {
        return wrap("""
            <p>Dear <strong>%s</strong>,</p>
            <p>Your package <strong>%s</strong> has been
               <span style="color:#059669;font-weight:bold;">collected and verified</span>
               by <strong>%s</strong> using OTP confirmation.</p>
            <p>This delivery is now complete. Thank you for using the
               JKUAT Mail Delivery System.</p>
            """.formatted(senderName, id, recipientName));
    }

    // RECIPIENT — VERIFIED
    private String buildRecipientVerifiedBody(String recipientName, String id) {
        return wrap("""
            <p>Dear <strong>%s</strong>,</p>
            <p>Your collection of package <strong>%s</strong> has been
               <span style="color:#059669;font-weight:bold;">confirmed</span>.</p>
            <p>Thank you for using the JKUAT Mail Delivery System.</p>
            """.formatted(recipientName, id));
    }

    // BOTH — DISPUTED
    private String buildDisputeBody(String name, String id, String role) {
        String context = role.equals("sender")
                ? "A dispute has been raised on your package."
                : "A dispute has been raised on a package addressed to you.";
        return wrap("""
            <p>Dear <strong>%s</strong>,</p>
            <p>%s</p>
            <p>Package ID: <strong>%s</strong></p>
            <p>Our team is reviewing the matter. Please contact
               <strong>0709715815</strong> for more information.</p>
            """.formatted(name, context, id));
    }

    /** Wraps content in the standard branded container. */
    private String wrap(String content) {
        return """
            <div style="font-family:Arial,sans-serif;max-width:540px;margin:auto;
                        border:1px solid #e5e7eb;border-radius:8px;padding:30px;">
                <div style="margin-bottom:20px;">
                    <h2 style="color:#1a56db;margin:0;">JKUAT Mail Delivery System</h2>
                    <p style="color:#6b7280;font-size:12px;margin:4px 0 0;">
                        Automated notification — please do not reply to this email.
                    </p>
                </div>
                %s
                <hr style="border:none;border-top:1px solid #e5e7eb;margin:24px 0 12px;">
                <p style="color:#aaa;font-size:11px;">
                    JKUAT Registry Office &mdash; Mail and Package Delivery System
                </p>
            </div>
            """.formatted(content);
    }
}