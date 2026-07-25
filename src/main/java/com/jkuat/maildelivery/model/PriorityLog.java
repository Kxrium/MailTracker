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
@Table(name = "priority_logs")
public class PriorityLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long priorityLogId;

    @ManyToOne
    @JoinColumn(name = "delivery_id", nullable = false)
    private DeliveryItem deliveryItem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliveryItem.Priority previousPriority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliveryItem.Priority newPriority;

    @ManyToOne
    @JoinColumn(name = "changed_by", nullable = false)
    private User changedBy;

    @Column(nullable = false)
    private String reason;

    @Column(updatable = false)
    private LocalDateTime changedAt;

    @PrePersist
    protected void onCreate() {
        changedAt = LocalDateTime.now();
    }
}