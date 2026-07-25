package com.jkuat.maildelivery.repository;

import com.jkuat.maildelivery.model.Dispute;
import com.jkuat.maildelivery.model.DeliveryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface DisputeRepository extends JpaRepository<Dispute, Long> {
    Optional<Dispute> findByDeliveryItem(DeliveryItem deliveryItem);
    List<Dispute> findByStatus(Dispute.DisputeStatus status);
}