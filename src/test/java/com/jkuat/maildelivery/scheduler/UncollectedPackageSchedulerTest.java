package com.jkuat.maildelivery.scheduler;

import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.repository.DeliveryItemRepository;
import com.jkuat.maildelivery.service.AuditLogService;
import com.jkuat.maildelivery.service.EmailService;
import com.jkuat.maildelivery.service.SmsService;
import com.jkuat.maildelivery.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UncollectedPackageSchedulerTest {

    @Mock private DeliveryItemRepository deliveryItemRepository;
    @Mock private EmailService emailService;
    @Mock private SmsService smsService;
    @Mock private AuditLogService auditLogService;
    @Mock private UserService userService;

    @InjectMocks
    private UncollectedPackageScheduler scheduler;

    private DeliveryItem itemDay4;
    private DeliveryItem itemDay5;
    private DeliveryItem itemDay6;
    private User recipient;

    @BeforeEach
    void setUp() {
        recipient = new User();
        recipient.setFullName("Test Recipient");
        recipient.setPhoneNumber("0712345678");
        recipient.setEmail("recipient@example.com");

        itemDay4 = new DeliveryItem();
        itemDay4.setDeliveryId("DEL-1");
        itemDay4.setRecipient(recipient);
        itemDay4.setLastStatusUpdatedAt(LocalDateTime.now().minusDays(4));

        itemDay5 = new DeliveryItem();
        itemDay5.setDeliveryId("DEL-2");
        itemDay5.setRecipient(recipient);
        itemDay5.setLastStatusUpdatedAt(LocalDateTime.now().minusDays(5));

        itemDay6 = new DeliveryItem();
        itemDay6.setDeliveryId("DEL-3");
        itemDay6.setRecipient(recipient);
        itemDay6.setLastStatusUpdatedAt(LocalDateTime.now().minusDays(6));
        itemDay6.setSenderPhone("0798765432");
        itemDay6.setSenderName("Sender Name");
    }

    @Test
    void testDay4Warning() {
        when(deliveryItemRepository.findByCurrentStatus(DeliveryItem.DeliveryStatus.DELIVERED))
                .thenReturn(List.of(itemDay4));

        scheduler.checkUncollectedPackages();

        verify(smsService, times(1)).sendSms(eq("0712345678"), contains("must be collected by TOMORROW"));
        verify(emailService, times(1)).sendUncollectedWarning(itemDay4, 1);
        verify(emailService, never()).sendRegistryStaffUncollectedAlert(any(), anyLong(), anyList());
    }

    @Test
    void testDay5FinalReminder() {
        when(deliveryItemRepository.findByCurrentStatus(DeliveryItem.DeliveryStatus.DELIVERED))
                .thenReturn(List.of(itemDay5));

        scheduler.checkUncollectedPackages();

        verify(smsService, times(1)).sendSms(eq("0712345678"), contains("FINAL REMINDER"));
        verify(emailService, times(1)).sendUncollectedWarning(itemDay5, 0);
        verify(emailService, times(1)).sendRegistryStaffUncollectedAlert(eq(itemDay5), eq(5L), anyList());
    }

    @Test
    void testDay6MarkedUncollected() {
        User systemUser = new User();
        systemUser.setFullName("System");

        when(deliveryItemRepository.findByCurrentStatus(DeliveryItem.DeliveryStatus.DELIVERED))
                .thenReturn(List.of(itemDay6));
        when(userService.getSystemUser()).thenReturn(systemUser);

        scheduler.checkUncollectedPackages();

        verify(deliveryItemRepository, times(1)).save(itemDay6);
        verify(auditLogService, times(1)).logEvent(eq(itemDay6), contains("Status automatically changed to: UNCOLLECTED"), eq(systemUser));
        verify(smsService, times(1)).sendSms(eq("0712345678"), contains("marked UNCOLLECTED after 6 days"));
        verify(smsService, times(1)).sendSms(eq("0798765432"), contains("has not been collected after 6 days"));
        verify(emailService, times(1)).sendUncollectedFlagged(itemDay6);
    }
}
