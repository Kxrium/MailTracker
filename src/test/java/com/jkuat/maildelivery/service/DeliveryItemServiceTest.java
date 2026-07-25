package com.jkuat.maildelivery.service;

import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.DeliveryItem.DeliveryStatus;
import com.jkuat.maildelivery.model.DeliveryItem.Priority;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.model.User.Role;
import com.jkuat.maildelivery.repository.DeliveryItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DeliveryItemService")
class DeliveryItemServiceTest {

    @Mock private DeliveryItemRepository deliveryItemRepository;
    @Mock private AuditLogService auditLogService;
    @Mock private SmsService smsService;
    @Mock private EmailService emailService;

    @InjectMocks
    private DeliveryItemService deliveryItemService;

    // ── Test fixtures ────────────────────────────────────────────────

    private DeliveryItem makeItem(DeliveryStatus status) {
        User recipient = new User();
        recipient.setUserId(1L);
        recipient.setFullName("Jane Recipient");
        recipient.setPhoneNumber("0712345678");
        recipient.setEmail("jane@example.com");
        recipient.setRole(Role.RECIPIENT);

        DeliveryItem item = new DeliveryItem();
        item.setDeliveryId("DEL-2026-ABC123");
        item.setRecipient(recipient);
        item.setSenderName("John Sender");
        item.setSenderPhone("0798765432");
        item.setDestination("Main Campus");
        item.setPriority(Priority.NORMAL);
        item.setCurrentStatus(status);
        item.setLastStatusUpdatedAt(LocalDateTime.now());
        return item;
    }

    private User makeUser(Role role) {
        User user = new User();
        user.setUserId(2L);
        user.setFullName("Test User");
        user.setEmail("test@jkuat.ac.ke");
        user.setPhoneNumber("0700000000");
        user.setRole(role);
        return user;
    }

    // ── registerItem ─────────────────────────────────────────────────

    @Nested
    @DisplayName("registerItem")
    class RegisterItem {

        @Test
        @DisplayName("saves item with REGISTERED status and generated delivery ID")
        void savesItemWithRegisteredStatus() {
            User registeredBy = makeUser(Role.REGISTRY_STAFF);
            User recipient    = makeUser(Role.RECIPIENT);

            when(deliveryItemRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            DeliveryItem saved = deliveryItemService.registerItem(
                    "Sender Name", "0711111111", "sender@mail.com",
                    recipient, registeredBy,
                    "Block A", Priority.URGENT, "Books");

            assertThat(saved.getCurrentStatus()).isEqualTo(DeliveryStatus.REGISTERED);
            assertThat(saved.getDeliveryId()).startsWith("DEL-");
            assertThat(saved.getPriority()).isEqualTo(Priority.URGENT);
            verify(auditLogService).logEvent(any(), contains("URGENT"), eq(registeredBy));
        }
    }

    // ── updateStatus — role permission checks ────────────────────────

    @Nested
    @DisplayName("updateStatus — IN_TRANSIT")
    class InTransit {

        @Test
        @DisplayName("REGISTRY_STAFF can mark item as IN_TRANSIT")
        void registryStaffCanMarkInTransit() {
            DeliveryItem item = makeItem(DeliveryStatus.REGISTERED);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));
            when(deliveryItemRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            DeliveryItem result = deliveryItemService.updateStatus(
                    "DEL-2026-ABC123", DeliveryStatus.IN_TRANSIT, makeUser(Role.REGISTRY_STAFF));

            assertThat(result.getCurrentStatus()).isEqualTo(DeliveryStatus.IN_TRANSIT);
        }

        @Test
        @DisplayName("COURIER can mark item as IN_TRANSIT")
        void courierCanMarkInTransit() {
            DeliveryItem item = makeItem(DeliveryStatus.REGISTERED);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));
            when(deliveryItemRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            DeliveryItem result = deliveryItemService.updateStatus(
                    "DEL-2026-ABC123", DeliveryStatus.IN_TRANSIT, makeUser(Role.COURIER));

            assertThat(result.getCurrentStatus()).isEqualTo(DeliveryStatus.IN_TRANSIT);
        }

        @Test
        @DisplayName("RECIPIENT_STAFF cannot mark item as IN_TRANSIT")
        void recipientStaffCannotMarkInTransit() {
            DeliveryItem item = makeItem(DeliveryStatus.REGISTERED);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));

            assertThatThrownBy(() -> deliveryItemService.updateStatus(
                    "DEL-2026-ABC123", DeliveryStatus.IN_TRANSIT, makeUser(Role.RECIPIENT_STAFF)))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Registry Staff or Couriers");
        }
    }

    @Nested
    @DisplayName("updateStatus — DELIVERED")
    class Delivered {

        @Test
        @DisplayName("COURIER can mark item as DELIVERED")
        void courierCanMarkDelivered() {
            DeliveryItem item = makeItem(DeliveryStatus.IN_TRANSIT);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));
            when(deliveryItemRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            DeliveryItem result = deliveryItemService.updateStatus(
                    "DEL-2026-ABC123", DeliveryStatus.DELIVERED, makeUser(Role.COURIER));

            assertThat(result.getCurrentStatus()).isEqualTo(DeliveryStatus.DELIVERED);
        }

        @Test
        @DisplayName("RECIPIENT_STAFF can mark item as DELIVERED")
        void recipientStaffCanMarkDelivered() {
            DeliveryItem item = makeItem(DeliveryStatus.IN_TRANSIT);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));
            when(deliveryItemRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            DeliveryItem result = deliveryItemService.updateStatus(
                    "DEL-2026-ABC123", DeliveryStatus.DELIVERED, makeUser(Role.RECIPIENT_STAFF));

            assertThat(result.getCurrentStatus()).isEqualTo(DeliveryStatus.DELIVERED);
        }

        @Test
        @DisplayName("REGISTRY_STAFF cannot mark item as DELIVERED")
        void registryStaffCannotMarkDelivered() {
            DeliveryItem item = makeItem(DeliveryStatus.IN_TRANSIT);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));

            assertThatThrownBy(() -> deliveryItemService.updateStatus(
                    "DEL-2026-ABC123", DeliveryStatus.DELIVERED, makeUser(Role.REGISTRY_STAFF)))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Registry Staff (sender end) cannot confirm delivery");
        }
    }

    @Nested
    @DisplayName("updateStatus — DISPUTED")
    class Disputed {

        @Test
        @DisplayName("REGISTRY_STAFF can raise a dispute")
        void registryStaffCanRaiseDispute() {
            DeliveryItem item = makeItem(DeliveryStatus.DELIVERED);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));
            when(deliveryItemRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            DeliveryItem result = deliveryItemService.updateStatus(
                    "DEL-2026-ABC123", DeliveryStatus.DISPUTED, makeUser(Role.REGISTRY_STAFF));

            assertThat(result.getCurrentStatus()).isEqualTo(DeliveryStatus.DISPUTED);
        }

        @Test
        @DisplayName("COURIER cannot raise a dispute")
        void courierCannotRaiseDispute() {
            DeliveryItem item = makeItem(DeliveryStatus.DELIVERED);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));

            assertThatThrownBy(() -> deliveryItemService.updateStatus(
                    "DEL-2026-ABC123", DeliveryStatus.DISPUTED, makeUser(Role.COURIER)))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Registry Staff or Recipient Staff");
        }
    }

    // ── Locked status guards ─────────────────────────────────────────

    @Nested
    @DisplayName("updateStatus — locked status guards")
    class LockedStatusGuards {

        @Test
        @DisplayName("cannot update a VERIFIED item — it is permanently locked")
        void cannotUpdateVerifiedItem() {
            DeliveryItem item = makeItem(DeliveryStatus.VERIFIED);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));

            assertThatThrownBy(() -> deliveryItemService.updateStatus(
                    "DEL-2026-ABC123", DeliveryStatus.IN_TRANSIT, makeUser(Role.REGISTRY_STAFF)))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("already been verified");
        }

        @Test
        @DisplayName("cannot update an UNCOLLECTED item manually")
        void cannotUpdateUncollectedItem() {
            DeliveryItem item = makeItem(DeliveryStatus.UNCOLLECTED);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));

            assertThatThrownBy(() -> deliveryItemService.updateStatus(
                    "DEL-2026-ABC123", DeliveryStatus.IN_TRANSIT, makeUser(Role.REGISTRY_STAFF)))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("marked uncollected");
        }

        @Test
        @DisplayName("cannot manually set status to VERIFIED")
        void cannotManuallySetVerified() {
            DeliveryItem item = makeItem(DeliveryStatus.DELIVERED);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));

            assertThatThrownBy(() -> deliveryItemService.updateStatus(
                    "DEL-2026-ABC123", DeliveryStatus.VERIFIED, makeUser(Role.REGISTRY_STAFF)))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("OTP verification process");
        }

        @Test
        @DisplayName("cannot manually set status to UNCOLLECTED")
        void cannotManuallySetUncollected() {
            DeliveryItem item = makeItem(DeliveryStatus.DELIVERED);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));

            assertThatThrownBy(() -> deliveryItemService.updateStatus(
                    "DEL-2026-ABC123", DeliveryStatus.UNCOLLECTED, makeUser(Role.REGISTRY_STAFF)))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("set automatically by the system");
        }

        @Test
        @DisplayName("cannot manually set status back to REGISTERED")
        void cannotManuallySetRegistered() {
            DeliveryItem item = makeItem(DeliveryStatus.IN_TRANSIT);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));

            assertThatThrownBy(() -> deliveryItemService.updateStatus(
                    "DEL-2026-ABC123", DeliveryStatus.REGISTERED, makeUser(Role.REGISTRY_STAFF)))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("cannot be set manually");
        }
    }

    // ── markVerifiedByOtp ────────────────────────────────────────────

    @Nested
    @DisplayName("markVerifiedByOtp")
    class MarkVerifiedByOtp {

        @Test
        @DisplayName("verifies a DELIVERED item successfully")
        void verifiesDeliveredItem() {
            DeliveryItem item = makeItem(DeliveryStatus.DELIVERED);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));
            when(deliveryItemRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            DeliveryItem result = deliveryItemService.markVerifiedByOtp(
                    "DEL-2026-ABC123", makeUser(Role.RECIPIENT_STAFF));

            assertThat(result.getCurrentStatus()).isEqualTo(DeliveryStatus.VERIFIED);
        }

        @Test
        @DisplayName("throws if item is not in DELIVERED status")
        void throwsIfNotDelivered() {
            DeliveryItem item = makeItem(DeliveryStatus.IN_TRANSIT);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));

            assertThatThrownBy(() -> deliveryItemService.markVerifiedByOtp(
                    "DEL-2026-ABC123", makeUser(Role.RECIPIENT_STAFF)))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("must be in DELIVERED status");
        }

        @Test
        @DisplayName("throws if item is already VERIFIED")
        void throwsIfAlreadyVerified() {
            DeliveryItem item = makeItem(DeliveryStatus.VERIFIED);
            when(deliveryItemRepository.findById("DEL-2026-ABC123")).thenReturn(Optional.of(item));

            assertThatThrownBy(() -> deliveryItemService.markVerifiedByOtp(
                    "DEL-2026-ABC123", makeUser(Role.RECIPIENT_STAFF)))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("already been verified");
        }
    }
}
