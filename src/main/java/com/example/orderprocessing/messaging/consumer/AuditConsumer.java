package com.example.orderprocessing.messaging.consumer;

import com.example.orderprocessing.config.RabbitMQConfig;
import com.example.orderprocessing.dto.OrderCreatedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class AuditConsumer {

    @RabbitListener(queues = RabbitMQConfig.AUDIT_QUEUE, containerFactory = "rabbitListenerContainerFactory")
    public void consume(OrderCreatedEvent event) {
        log.info(
                "AUDIT | orderId={} | product={} | qty={} | ts={}",
                event.getOrderId(),
                event.getProductName(),
                event.getQuantity(),
                event.getOccurredAt()
        );
    }
}
