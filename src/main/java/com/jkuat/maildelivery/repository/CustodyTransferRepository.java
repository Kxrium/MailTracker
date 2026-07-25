package com.jkuat.maildelivery.repository;

import com.jkuat.maildelivery.model.CustodyTransfer;
import com.jkuat.maildelivery.model.DeliveryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface CustodyTransferRepository extends JpaRepository<CustodyTransfer, Long> {
    List<CustodyTransfer> findByDeliveryItem(DeliveryItem deliveryItem);
}