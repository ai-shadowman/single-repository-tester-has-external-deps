package com.shadowman.orders.messaging;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MessagingConfig {

    public static final String EXCHANGE = "orders.events";

    /** Declared on the broker by Boot's RabbitAdmin when the first connection opens. */
    @Bean
    public TopicExchange ordersEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    /** Boot sets this on its RabbitTemplate: JSON bodies, content type application/json, UTF-8. */
    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
