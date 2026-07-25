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
@Table(name = "otp_verifications")
public class OtpVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long otpId;

    // In OtpVerification.java — add this field
@Column(name = "delivery_channel")
private String deliveryChannel; // "SMS" or "Email (SMS fallback)"

    @ManyToOne
    @JoinColumn(name = "delivery_id", nullable = false)
    private DeliveryItem deliveryItem;

    @ManyToOne
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @Column(nullable = false)
    private String otpCode;

    @Column(updatable = false)
    private LocalDateTime generatedAt;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OtpStatus status = OtpStatus.ACTIVE;

    @PrePersist
    protected void onCreate() {
        generatedAt = LocalDateTime.now();
        expiresAt = generatedAt.plusMinutes(10);
    }

    public enum OtpStatus {
        ACTIVE, USED, EXPIRED
    }
}