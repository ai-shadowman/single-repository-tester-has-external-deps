package com.shadowman.orders.messaging;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shadowman.orders.domain.Order;
import com.shadowman.orders.domain.OrderItem;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

public class OrderEventPublisherTest {

    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final OrderEventPublisher publisher = new OrderEventPublisher(rabbitTemplate);
    private final Order order = new Order("o-1", "c-1",
            List.of(new OrderItem("SKU-1001", 2, 500), new OrderItem("SKU-2001", 1, 299)),
            List.of("r1", "r2"), DateTime.now(DateTimeZone.UTC));

    @Test
    public void placedEventMatchesTheContract() throws Exception {
        publisher.publishPlaced(order);

        ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(eq("orders.events"), eq("order.placed"), event.capture());

        // serialize exactly as the application's RabbitTemplate does
        Message message = new MessagingConfig().messageConverter()
                .toMessage(event.getValue(), new MessageProperties());
        MessageProperties properties = message.getMessageProperties();
        assertEquals("application/json", properties.getContentType());
        assertEquals("UTF-8", properties.getContentEncoding());
        assertEquals(MessageDeliveryMode.PERSISTENT, properties.getDeliveryMode());

        JsonNode json = new ObjectMapper().readTree(message.getBody());
        assertEquals(Set.of("eventId", "eventType", "orderId", "customerId", "items", "totalCents", "occurredAt"),
                fieldNames(json));
        assertEquals("ORDER_PLACED", json.get("eventType").asText());
        assertEquals("o-1", json.get("orderId").asText());
        assertEquals("c-1", json.get("customerId").asText());
        assertEquals(1299, json.get("totalCents").asLong());
        String eventId = json.get("eventId").asText();
        assertEquals(eventId, UUID.fromString(eventId).toString());
        assertTrue(json.get("occurredAt").asText(),
                json.get("occurredAt").asText().matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}Z"));

        JsonNode item = json.get("items").get(0);
        assertEquals(Set.of("sku", "quantity"), fieldNames(item));
        assertEquals("SKU-1001", item.get("sku").asText());
        assertEquals(2, item.get("quantity").asInt());
        assertEquals(2, json.get("items").size());
    }

    @Test
    public void cancelledEventUsesTheCancelledRoutingKey() {
        publisher.publishCancelled(order);

        ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate).convertAndSend(eq("orders.events"), eq("order.cancelled"), event.capture());
        assertEquals(OrderEvent.Type.ORDER_CANCELLED, ((OrderEvent) event.getValue()).getEventType());
    }

    private static Set<String> fieldNames(JsonNode node) {
        Set<String> names = new HashSet<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }
}
