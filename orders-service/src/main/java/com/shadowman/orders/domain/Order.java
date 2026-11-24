package com.shadowman.orders.domain;

import java.util.List;
import org.apache.commons.lang.Validate;
import org.joda.time.DateTime;

/** A placed order and the inventory reservations that back it. */
public class Order {

    private final String id;
    private final String customerId;
    private final List<OrderItem> items;
    private final List<String> reservationIds;
    private final DateTime createdAt;
    private volatile OrderStatus status = OrderStatus.PLACED;

    public Order(String id, String customerId, List<OrderItem> items, List<String> reservationIds,
            DateTime createdAt) {
        Validate.notEmpty(id, "id is required");
        Validate.notEmpty(customerId, "customerId is required");
        Validate.notEmpty(items, "an order needs at least one item");
        this.id = id;
        this.customerId = customerId;
        this.items = List.copyOf(items);
        this.reservationIds = List.copyOf(reservationIds);
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public List<String> getReservationIds() {
        return reservationIds;
    }

    public DateTime getCreatedAt() {
        return createdAt;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public long getTotalCents() {
        return items.stream().mapToLong(OrderItem::getLineTotalCents).reduce(0L, Math::addExact);
    }

    public void cancel() {
        status = OrderStatus.CANCELLED;
    }
}
