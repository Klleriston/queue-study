package com.example.orderprocessing.repository;

import com.example.orderprocessing.entity.Order;
import com.example.orderprocessing.entity.OrderStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    List<Order> findByStatus(OrderStatus status);
}
