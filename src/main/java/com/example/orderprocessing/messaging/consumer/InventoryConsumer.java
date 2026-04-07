package com.example.orderprocessing.messaging.consumer;

import com.example.orderprocessing.config.RabbitMQConfig;
import com.example.orderprocessing.dto.OrderCreatedEvent;
import com.example.orderprocessing.entity.OrderStatus;
import com.example.orderprocessing.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class InventoryConsumer {

    private final OrderService orderService;

    @RabbitListener(queues = RabbitMQConfig.INVENTORY_QUEUE, containerFactory = "rabbitListenerContainerFactory")
    public void consume(OrderCreatedEvent event) {
        log.info("INVENTORY | Processing orderId={}", event.getOrderId());
        orderService.updateStatus(event.getOrderId(), OrderStatus.PROCESSING);

        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AmqpRejectAndDontRequeueException("Processing interrupted", e);
        }

        if (Math.random() < 0.3) {
            throw new AmqpRejectAndDontRequeueException("Simulated inventory processing failure for orderId=" + event.getOrderId());
        }

        orderService.updateStatus(event.getOrderId(), OrderStatus.COMPLETED);
        log.info("INVENTORY | Completed orderId={}", event.getOrderId());
    }
}
