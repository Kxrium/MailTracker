package com.jkuat.maildelivery.repository;

import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface DeliveryItemRepository extends JpaRepository<DeliveryItem, String> {
    List<DeliveryItem> findByRecipient(User recipient);
    List<DeliveryItem> findByCurrentStatus(DeliveryItem.DeliveryStatus status);
    List<DeliveryItem> findByPriority(DeliveryItem.Priority priority);
    List<DeliveryItem> findAllByOrderByCreatedAtDesc();
}