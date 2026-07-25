package com.jkuat.maildelivery.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "delivery_items")
public class DeliveryItem {

    @Id
    private String deliveryId;

    @Column(nullable = false)
    private String senderName;

    @Column
    private String senderPhone;

    @Column
private String senderEmail;

    @ManyToOne
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @ManyToOne
    @JoinColumn(name = "registered_by", nullable = false)
    private User registeredBy;

    @Column(nullable = false)
    private String destination;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Priority priority = Priority.NORMAL;

    @Column
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliveryStatus currentStatus = DeliveryStatus.REGISTERED;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    @Column
private LocalDateTime lastStatusUpdatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public enum Priority {
        NORMAL, URGENT, CRITICAL
    }

    public enum DeliveryStatus {
        REGISTERED, IN_TRANSIT, DELIVERY_ATTEMPTED,
        DELIVERED, VERIFIED, DISPUTED, UNCOLLECTED , RETURNED_TO_SENDER
    }
 
}