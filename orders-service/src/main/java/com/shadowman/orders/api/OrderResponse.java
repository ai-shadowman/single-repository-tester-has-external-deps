package com.shadowman.orders.api;

import com.shadowman.orders.domain.Order;
import com.shadowman.orders.domain.OrderItem;
import com.shadowman.orders.domain.OrderStatus;
import java.util.List;

public final class OrderResponse {

    private final String id;
    private final String customerId;
    private final OrderStatus status;
    private final List<OrderItem> items;
    private final long totalCents;
    private final String createdAt;

    private OrderResponse(Order order) {
        this.id = order.getId();
        this.customerId = order.getCustomerId();
        this.status = order.getStatus();
        this.items = order.getItems();
        this.totalCents = order.getTotalCents();
        this.createdAt = order.getCreatedAt().toString();
    }

    public static OrderResponse from(Order order) {
        return new OrderResponse(order);
    }

    public String getId() {
        return id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public long getTotalCents() {
        return totalCents;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
