package com.jkuat.maildelivery.repository;

import com.jkuat.maildelivery.model.OtpVerification;
import com.jkuat.maildelivery.model.DeliveryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface OtpVerificationRepository extends JpaRepository<OtpVerification, Long> {
    Optional<OtpVerification> findByDeliveryItemAndStatus(
        DeliveryItem deliveryItem, 
        OtpVerification.OtpStatus status
    );
}