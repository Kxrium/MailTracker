package com.jkuat.maildelivery.service;

import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.DeliveryItem.DeliveryStatus;
import com.jkuat.maildelivery.model.OtpVerification;
import com.jkuat.maildelivery.model.OtpVerification.OtpStatus;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.model.User.Role;
import com.jkuat.maildelivery.repository.OtpVerificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OtpService")
class OtpServiceTest {

    @Mock private OtpVerificationRepository otpVerificationRepository;
    @Mock private DeliveryItemService deliveryItemService;
    @Mock private AuditLogService auditLogService;
    @Mock private SmsService smsService;
    @Mock private EmailService emailService;

    @InjectMocks
    private OtpService otpService;

    // ── Test fixtures ────────────────────────────────────────────────

    private User makeRecipient() {
        User user = new User();
        user.setUserId(1L);
        user.setFullName("Jane Recipient");
        user.setPhoneNumber("0712345678");
        user.setEmail("jane@example.com");
        user.setRole(Role.RECIPIENT);
        return user;
    }

    private User makeStaff() {
        User user = new User();
        user.setUserId(2L);
        user.setFullName("Staff Member");
        user.setEmail("staff@jkuat.ac.ke");
        user.setPhoneNumber("0700000000");
        user.setRole(Role.RECIPIENT_STAFF);
        return user;
    }

    private DeliveryItem makeDeliveredItem() {
        DeliveryItem item = new DeliveryItem();
        item.setDeliveryId("DEL-2026-ABC123");
        item.setRecipient(makeRecipient());
        item.setSenderName("John Sender");
        item.setDestination("Main Campus");
        item.setCurrentStatus(DeliveryStatus.DELIVERED);
        item.setLastStatusUpdatedAt(LocalDateTime.now());
        return item;
    }

    private OtpVerification makeActiveOtp(DeliveryItem item, String code, LocalDateTime expiresAt) {
        OtpVerification otp = new OtpVerification();
        otp.setOtpId(1L);
        otp.setDeliveryItem(item);
        otp.setRecipient(item.getRecipient());
        otp.setOtpCode(code);
        otp.setStatus(OtpStatus.ACTIVE);
        otp.setExpiresAt(expiresAt);
        return otp;
    }

    // ── generateAndSendOtp ───────────────────────────────────────────

    @Nested
    @DisplayName("generateAndSendOtp")
    class GenerateAndSendOtp {

        @Test
        @DisplayName("sends OTP via SMS when SMS succeeds")
        void sendsViaSmsWhenSmsSucceeds() {
            DeliveryItem item = makeDeliveredItem();
            when(deliveryItemService.getById("DEL-2026-ABC123")).thenReturn(item);
            when(otpVerificationRepository.findByDeliveryItemAndStatus(item, OtpStatus.ACTIVE))
                    .thenReturn(Optional.empty());
            when(otpVerificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            OtpVerification result = otpService.generateAndSendOtp("DEL-2026-ABC123", makeStaff());

            verify(smsService).sendSms(eq("0712345678"), anyString());
            verify(emailService, never()).sendOtpEmail(any(), any(), any(), any());
            assertThat(result.getStatus()).isEqualTo(OtpStatus.ACTIVE);
        }

        @Test
        @DisplayName("falls back to email when SMS throws an exception")
        void fallsBackToEmailWhenSmsFails() {
            DeliveryItem item = makeDeliveredItem();
            when(deliveryItemService.getById("DEL-2026-ABC123")).thenReturn(item);
            when(otpVerificationRepository.findByDeliveryItemAndStatus(item, OtpStatus.ACTIVE))
                    .thenReturn(Optional.empty());
            when(otpVerificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));
            doThrow(new RuntimeException("SMS provider unavailable"))
                    .when(smsService).sendSms(anyString(), anyString());
            when(emailService.sendOtpEmail(anyString(), anyString(), anyString(), anyString()))
                    .thenReturn(true);

            OtpVerification result = otpService.generateAndSendOtp("DEL-2026-ABC123", makeStaff());

            verify(emailService).sendOtpEmail(eq("jane@example.com"), anyString(),
                    eq("DEL-2026-ABC123"), anyString());
            assertThat(result.getDeliveryChannel()).contains("Email");
        }

        @Test
        @DisplayName("throws when SMS fails and recipient has no email")
        void throwsWhenSmsFailsAndNoEmail() {
            DeliveryItem item = makeDeliveredItem();
            item.getRecipient().setEmail(null);

            when(deliveryItemService.getById("DEL-2026-ABC123")).thenReturn(item);
            when(otpVerificationRepository.findByDeliveryItemAndStatus(item, OtpStatus.ACTIVE))
                    .thenReturn(Optional.empty());
            when(otpVerificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));
            doThrow(new RuntimeException("SMS failed"))
                    .when(smsService).sendSms(anyString(), anyString());

            assertThatThrownBy(() -> otpService.generateAndSendOtp("DEL-2026-ABC123", makeStaff()))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("no email address is registered");
        }

        @Test
        @DisplayName("throws when both SMS and email fail")
        void throwsWhenBothChannelsFail() {
            DeliveryItem item = makeDeliveredItem();
            when(deliveryItemService.getById("DEL-2026-ABC123")).thenReturn(item);
            when(otpVerificationRepository.findByDeliveryItemAndStatus(item, OtpStatus.ACTIVE))
                    .thenReturn(Optional.empty());
            when(otpVerificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));
            doThrow(new RuntimeException("SMS failed"))
                    .when(smsService).sendSms(anyString(), anyString());
            when(emailService.sendOtpEmail(anyString(), anyString(), anyString(), anyString()))
                    .thenReturn(false);

            assertThatThrownBy(() -> otpService.generateAndSendOtp("DEL-2026-ABC123", makeStaff()))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("OTP could not be delivered");
        }

        @Test
        @DisplayName("invalidates existing active OTP before generating a new one")
        void invalidatesExistingActiveOtp() {
            DeliveryItem item = makeDeliveredItem();
            OtpVerification existingOtp = makeActiveOtp(item, "111111",
                    LocalDateTime.now().plusMinutes(5));

            when(deliveryItemService.getById("DEL-2026-ABC123")).thenReturn(item);
            when(otpVerificationRepository.findByDeliveryItemAndStatus(item, OtpStatus.ACTIVE))
                    .thenReturn(Optional.of(existingOtp));
            when(otpVerificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            otpService.generateAndSendOtp("DEL-2026-ABC123", makeStaff());

            assertThat(existingOtp.getStatus()).isEqualTo(OtpStatus.EXPIRED);
            verify(otpVerificationRepository, atLeast(1)).save(existingOtp);
        }
    }

    // ── verifyOtp ────────────────────────────────────────────────────

    @Nested
    @DisplayName("verifyOtp")
    class VerifyOtp {

        @Test
        @DisplayName("returns true and marks item VERIFIED when OTP is correct and not expired")
        void successfulVerification() {
            DeliveryItem item = makeDeliveredItem();
            OtpVerification otp = makeActiveOtp(item, "123456",
                    LocalDateTime.now().plusMinutes(5));

            when(deliveryItemService.getById("DEL-2026-ABC123")).thenReturn(item);
            when(otpVerificationRepository.findByDeliveryItemAndStatus(item, OtpStatus.ACTIVE))
                    .thenReturn(Optional.of(otp));
            when(otpVerificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            boolean result = otpService.verifyOtp(
                    "DEL-2026-ABC123", "123456", makeStaff(), "12345678");

            assertThat(result).isTrue();
            assertThat(otp.getStatus()).isEqualTo(OtpStatus.USED);
           verify(deliveryItemService).markVerifiedByOtp(eq("DEL-2026-ABC123"), any());
        }

        @Test
        @DisplayName("throws when OTP code is wrong")
        void throwsWhenOtpIsWrong() {
            DeliveryItem item = makeDeliveredItem();
            OtpVerification otp = makeActiveOtp(item, "123456",
                    LocalDateTime.now().plusMinutes(5));

            when(deliveryItemService.getById("DEL-2026-ABC123")).thenReturn(item);
            when(otpVerificationRepository.findByDeliveryItemAndStatus(item, OtpStatus.ACTIVE))
                    .thenReturn(Optional.of(otp));

            assertThatThrownBy(() -> otpService.verifyOtp(
                    "DEL-2026-ABC123", "999999", makeStaff(), "12345678"))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Invalid OTP");
        }

        @Test
        @DisplayName("throws and marks OTP EXPIRED when it has passed its expiry time")
        void throwsAndExpiresOtpWhenExpired() {
            DeliveryItem item = makeDeliveredItem();
            OtpVerification otp = makeActiveOtp(item, "123456",
                    LocalDateTime.now().minusMinutes(1)); // already expired

            when(deliveryItemService.getById("DEL-2026-ABC123")).thenReturn(item);
            when(otpVerificationRepository.findByDeliveryItemAndStatus(item, OtpStatus.ACTIVE))
                    .thenReturn(Optional.of(otp));
            when(otpVerificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            assertThatThrownBy(() -> otpService.verifyOtp(
                    "DEL-2026-ABC123", "123456", makeStaff(), "12345678"))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("OTP has expired");

            assertThat(otp.getStatus()).isEqualTo(OtpStatus.EXPIRED);
        }

        @Test
        @DisplayName("throws when no active OTP exists for the delivery")
        void throwsWhenNoActiveOtpExists() {
            DeliveryItem item = makeDeliveredItem();
            when(deliveryItemService.getById("DEL-2026-ABC123")).thenReturn(item);
            when(otpVerificationRepository.findByDeliveryItemAndStatus(item, OtpStatus.ACTIVE))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> otpService.verifyOtp(
                    "DEL-2026-ABC123", "123456", makeStaff(), "12345678"))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("No active OTP found");
        }

        @Test
        @DisplayName("records recipient ID number in audit log when provided")
        void recordsRecipientIdInAuditLog() {
            DeliveryItem item = makeDeliveredItem();
            OtpVerification otp = makeActiveOtp(item, "123456",
                    LocalDateTime.now().plusMinutes(5));

            when(deliveryItemService.getById("DEL-2026-ABC123")).thenReturn(item);
            when(otpVerificationRepository.findByDeliveryItemAndStatus(item, OtpStatus.ACTIVE))
                    .thenReturn(Optional.of(otp));
            when(otpVerificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            otpService.verifyOtp("DEL-2026-ABC123", "123456", makeStaff(), "ID-98765");

            ArgumentCaptor<String> descCaptor = ArgumentCaptor.forClass(String.class);
            verify(auditLogService).logEvent(any(), descCaptor.capture(), any());
            assertThat(descCaptor.getValue()).contains("ID-98765");
        }

        @Test
        @DisplayName("notes in audit log when no recipient ID was captured")
        void notesWhenNoRecipientIdProvided() {
            DeliveryItem item = makeDeliveredItem();
            OtpVerification otp = makeActiveOtp(item, "123456",
                    LocalDateTime.now().plusMinutes(5));

            when(deliveryItemService.getById("DEL-2026-ABC123")).thenReturn(item);
            when(otpVerificationRepository.findByDeliveryItemAndStatus(item, OtpStatus.ACTIVE))
                    .thenReturn(Optional.of(otp));
            when(otpVerificationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            otpService.verifyOtp("DEL-2026-ABC123", "123456", makeStaff(), null);

            ArgumentCaptor<String> descCaptor = ArgumentCaptor.forClass(String.class);
            verify(auditLogService).logEvent(any(), descCaptor.capture(), any());
            assertThat(descCaptor.getValue()).contains("not captured");
        }
    }
}
