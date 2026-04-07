package com.example.orderprocessing.messaging.consumer;

import com.example.orderprocessing.config.RabbitMQConfig;
import com.example.orderprocessing.dto.OrderCreatedEvent;
import com.example.orderprocessing.entity.OrderStatus;
import com.example.orderprocessing.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DeadLetterConsumer {

    private final OrderService orderService;

    @RabbitListener(queues = RabbitMQConfig.DEAD_LETTER_QUEUE, containerFactory = "rabbitListenerContainerFactory")
    public void consume(OrderCreatedEvent event) {
        log.error("DEAD_LETTER | Processamento falhou para orderId={}", event.getOrderId());
        orderService.updateStatus(event.getOrderId(), OrderStatus.FAILED);
    }
}
