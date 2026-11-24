package com.shadowman.orders.service;

import com.shadowman.inventory.model.Reservation;
import com.shadowman.orders.domain.Order;
import com.shadowman.orders.domain.OrderItem;
import com.shadowman.orders.domain.OrderStatus;
import com.shadowman.orders.inventory.InventoryGateway;
import com.shadowman.orders.messaging.OrderEventPublisher;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Places orders by reserving every item first; an order is stored and announced only when all
 * reservations succeed. Cancelling releases the reservations and announces the cancellation once.
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final InventoryGateway inventory;
    private final OrderRepository repository;
    private final OrderEventPublisher publisher;

    public OrderService(InventoryGateway inventory, OrderRepository repository, OrderEventPublisher publisher) {
        this.inventory = inventory;
        this.repository = repository;
        this.publisher = publisher;
    }

    /**
     * @throws InsufficientStockException an item could not be reserved
     * @throws com.shadowman.inventory.client.InventoryUnavailableException inventory is down or too slow
     */
    public Order placeOrder(String customerId, List<OrderItem> items) {
        String orderId = UUID.randomUUID().toString();
        List<String> reservationIds = new ArrayList<>();
        try {
            for (OrderItem item : items) {
                Reservation reservation = inventory.reserve(orderId, item.getSku(), item.getQuantity());
                if (!reservation.isReserved()) {
                    throw new InsufficientStockException(item.getSku(), reservation.getReason());
                }
                reservationIds.add(reservation.getReservationId());
            }
        } catch (RuntimeException e) {
            releaseQuietly(orderId, reservationIds);
            throw e;
        }

        Order order = new Order(orderId, customerId, items, reservationIds, DateTime.now(DateTimeZone.UTC));
        repository.save(order);
        publisher.publishPlaced(order);
        return order;
    }

    public Order getOrder(String orderId) {
        return repository.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    public Order cancelOrder(String orderId) {
        Order order = getOrder(orderId);
        // one lock per order, so a cancel racing another cancel releases and publishes only once
        synchronized (order) {
            if (order.getStatus() == OrderStatus.CANCELLED) {
                return order;
            }
            for (String reservationId : order.getReservationIds()) {
                inventory.release(reservationId);
            }
            order.cancel();
        }
        publisher.publishCancelled(order);
        return order;
    }

    /** Best-effort rollback; never hides the failure that caused it. */
    private void releaseQuietly(String orderId, List<String> reservationIds) {
        for (String reservationId : reservationIds) {
            try {
                inventory.release(reservationId);
            } catch (RuntimeException e) {
                log.warn("order {}: could not release reservation {}: {}", orderId, reservationId, e.toString());
            }
        }
    }
}
