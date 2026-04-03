package com.etaengine.repository;

import com.etaengine.model.Order;
import com.etaengine.model.OrderStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    List<Order> findByAssignedPartnerIdAndStatusIn(UUID partnerId, List<OrderStatus> statuses);

    List<Order> findByStatusIn(List<OrderStatus> statuses);
}
