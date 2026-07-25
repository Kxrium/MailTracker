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
@Table(name = "custody_transfers")
public class CustodyTransfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long transferId;
    
    @ManyToOne
@JoinColumn(name = "courier_user_id", nullable = true)
private User courierUser;

    @ManyToOne
    @JoinColumn(name = "delivery_id", nullable = false)
    private DeliveryItem deliveryItem;

    @ManyToOne
    @JoinColumn(name = "transferred_by", nullable = false)
    private User transferredBy;

    @Column(nullable = false)
    private String courierName;

    @Column(nullable = false)
    private String courierContact;

    @Column
    private String waybillNumber;

    @Column
    private String notes;

    @Column(updatable = false)
    private LocalDateTime transferTimestamp;

    @PrePersist
    protected void onCreate() {
        transferTimestamp = LocalDateTime.now();
    }
}