package com.shadowman.orders.inventory;

import com.shadowman.inventory.client.InventoryClient;
import com.shadowman.inventory.model.Reservation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The order side's view of the inventory service. Errors from {@link InventoryClient} pass through:
 * {@code InventoryUnavailableException} when the service is down or slow.
 */
@Component
public class InventoryGateway {

    private static final Logger log = LoggerFactory.getLogger(InventoryGateway.class);

    private final InventoryClient client;

    public InventoryGateway(InventoryClient client) {
        this.client = client;
    }

    public Reservation reserve(String orderId, String sku, int quantity) {
        Reservation reservation = client.reserve(orderId, sku, quantity);
        if (!reservation.isReserved()) {
            log.info("order {}: {} x{} refused: {}", orderId, sku, quantity, reservation.getReason());
        }
        return reservation;
    }

    public void release(String reservationId) {
        if (!client.release(reservationId)) {
            log.info("reservation {} was already released or unknown", reservationId);
        }
    }

    public int availableStock(String sku) {
        return client.checkStock(sku);
    }
}
