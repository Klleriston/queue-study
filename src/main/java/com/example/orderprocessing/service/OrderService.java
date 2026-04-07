package com.example.orderprocessing.service;

import com.example.orderprocessing.dto.OrderCreatedEvent;
import com.example.orderprocessing.dto.OrderRequest;
import com.example.orderprocessing.dto.OrderResponse;
import com.example.orderprocessing.entity.Order;
import com.example.orderprocessing.entity.OrderStatus;
import com.example.orderprocessing.exception.OrderNotFoundException;
import com.example.orderprocessing.mapper.OrderMapper;
import com.example.orderprocessing.messaging.publisher.OrderEventPublisher;
import com.example.orderprocessing.repository.OrderRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;
    private final OrderEventPublisher orderEventPublisher;

    @Transactional
    public OrderResponse createOrder(OrderRequest request) {
        Order order = orderMapper.toEntity(request);
        order.setStatus(OrderStatus.PENDING);

        Order savedOrder = orderRepository.save(order);

        OrderCreatedEvent event = OrderCreatedEvent.builder()
                .orderId(savedOrder.getId())
                .customerName(savedOrder.getCustomerName())
                .productName(savedOrder.getProductName())
                .quantity(savedOrder.getQuantity())
                .occurredAt(LocalDateTime.now())
                .build();

        orderEventPublisher.publishOrderCreated(event);
        return orderMapper.toResponse(savedOrder);
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> getAllOrders(Pageable pageable) {
        return orderRepository.findAll(pageable).map(orderMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(UUID id) {
        return orderMapper.toResponse(findOrderById(id));
    }

    @Transactional
    public OrderResponse updateOrder(UUID id, OrderRequest request) {
        Order order = findOrderById(id);
        orderMapper.updateEntity(request, order);
        return orderMapper.toResponse(orderRepository.save(order));
    }

    @Transactional
    public void deleteOrder(UUID id) {
        if (!orderRepository.existsById(id)) {
            throw new OrderNotFoundException(id);
        }
        orderRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByStatus(OrderStatus status) {
        return orderRepository.findByStatus(status).stream()
                .map(orderMapper::toResponse)
                .toList();
    }

    @Transactional
    public void updateStatus(UUID orderId, OrderStatus status) {
        Order order = findOrderById(orderId);
        order.setStatus(status);
        orderRepository.save(order);
    }

    private Order findOrderById(UUID id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }
}
