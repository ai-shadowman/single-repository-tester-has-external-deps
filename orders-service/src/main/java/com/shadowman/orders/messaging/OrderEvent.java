package com.shadowman.orders.messaging;

import com.shadowman.orders.domain.Order;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;

/**
 * The JSON message read by shipping-notifier. Its getters are the wire contract: add none
 * without changing the consumer.
 */
public final class OrderEvent {

    public enum Type {
        ORDER_PLACED("order.placed"),
        ORDER_CANCELLED("order.cancelled");

        private final String routingKey;

        Type(String routingKey) {
            this.routingKey = routingKey;
        }

        public String routingKey() {
            return routingKey;
        }
    }

    public static final class Item {

        private final String sku;
        private final int quantity;

        Item(String sku, int quantity) {
            this.sku = sku;
            this.quantity = quantity;
        }

        public String getSku() {
            return sku;
        }

        public int getQuantity() {
            return quantity;
        }
    }

    private final String eventId;
    private final Type eventType;
    private final String orderId;
    private final String customerId;
    private final List<Item> items;
    private final long totalCents;
    private final String occurredAt;

    private OrderEvent(Type eventType, Order order) {
        this.eventId = UUID.randomUUID().toString();
        this.eventType = eventType;
        this.orderId = order.getId();
        this.customerId = order.getCustomerId();
        this.items = order.getItems().stream()
                .map(item -> new Item(item.getSku(), item.getQuantity()))
                .collect(Collectors.toList());
        this.totalCents = order.getTotalCents();
        // Joda's ISO format with millis; in UTC the offset prints as "Z"
        this.occurredAt = DateTime.now(DateTimeZone.UTC).toString();
    }

    public static OrderEvent of(Type eventType, Order order) {
        return new OrderEvent(eventType, order);
    }

    public String getEventId() {
        return eventId;
    }

    public Type getEventType() {
        return eventType;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public List<Item> getItems() {
        return items;
    }

    public long getTotalCents() {
        return totalCents;
    }

    public String getOccurredAt() {
        return occurredAt;
    }
}
