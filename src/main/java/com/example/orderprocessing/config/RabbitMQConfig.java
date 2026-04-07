package com.example.orderprocessing.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.Map;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Qualifier;

@Configuration
public class RabbitMQConfig {

    public static final String ORDERS_EXCHANGE = "orders.exchange";
    public static final String ORDERS_DLX = "orders.dlx";
    public static final String ORDERS_CREATED_ROUTING_KEY = "orders.created";
    public static final String ORDERS_DEAD_ROUTING_KEY = "orders.dead";

    public static final String INVENTORY_QUEUE = "orders.inventory.queue";
    public static final String AUDIT_QUEUE = "orders.audit.queue";
    public static final String NOTIFICATION_QUEUE = "orders.notification.queue";
    public static final String DEAD_LETTER_QUEUE = "orders.dlq";

    @Bean
    public TopicExchange ordersExchange() {
        return new TopicExchange(ORDERS_EXCHANGE);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(ORDERS_DLX);
    }

    @Bean
    public Queue inventoryQueue() {
        return new Queue(INVENTORY_QUEUE, true, false, false, queueArgs());
    }

    @Bean
    public Queue auditQueue() {
        return new Queue(AUDIT_QUEUE, true, false, false, queueArgs());
    }

    @Bean
    public Queue notificationQueue() {
        return new Queue(NOTIFICATION_QUEUE, true, false, false, queueArgs());
    }

    @Bean
    public Queue deadLetterQueue() {
        return new Queue(DEAD_LETTER_QUEUE, true);
    }

    @Bean
    public Binding inventoryBinding(TopicExchange ordersExchange,
                                    @Qualifier("inventoryQueue") Queue inventoryQueue) {
        return BindingBuilder.bind(inventoryQueue).to(ordersExchange).with(ORDERS_CREATED_ROUTING_KEY);
    }

    @Bean
    public Binding auditBinding(TopicExchange ordersExchange,
                                @Qualifier("auditQueue") Queue auditQueue) {
        return BindingBuilder.bind(auditQueue).to(ordersExchange).with(ORDERS_CREATED_ROUTING_KEY);
    }

    @Bean
    public Binding notificationBinding(TopicExchange ordersExchange,
                                       @Qualifier("notificationQueue") Queue notificationQueue) {
        return BindingBuilder.bind(notificationQueue).to(ordersExchange).with(ORDERS_CREATED_ROUTING_KEY);
    }

    @Bean
    public Binding deadLetterBinding(DirectExchange deadLetterExchange,
                                     @Qualifier("deadLetterQueue") Queue deadLetterQueue) {
        return BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(ORDERS_DEAD_ROUTING_KEY);
    }

    @Bean
    public Jackson2JsonMessageConverter jackson2JsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         Jackson2JsonMessageConverter converter) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(converter);
        return rabbitTemplate;
    }

    @Bean(name = "rabbitListenerContainerFactory")
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            Jackson2JsonMessageConverter converter
    ) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(converter);
        factory.setPrefetchCount(1);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }

    private Map<String, Object> queueArgs() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", ORDERS_DLX);
        args.put("x-dead-letter-routing-key", ORDERS_DEAD_ROUTING_KEY);
        args.put("x-message-ttl", 60000);
        return args;
    }
}
