package com.shadowman.orders.messaging;

import com.shadowman.orders.domain.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Publishes order events to the {@value MessagingConfig#EXCHANGE} topic exchange. Delivery is
 * persistent: that is Spring AMQP's default for every message it sends.
 */
@Component
public class OrderEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public OrderEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishPlaced(Order order) {
        publish(OrderEvent.of(OrderEvent.Type.ORDER_PLACED, order));
    }

    public void publishCancelled(Order order) {
        publish(OrderEvent.of(OrderEvent.Type.ORDER_CANCELLED, order));
    }

    private void publish(OrderEvent event) {
        String routingKey = event.getEventType().routingKey();
        rabbitTemplate.convertAndSend(MessagingConfig.EXCHANGE, routingKey, event);
        log.info("published {} {} for order {}", routingKey, event.getEventId(), event.getOrderId());
    }
}
