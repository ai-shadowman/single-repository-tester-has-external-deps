package com.shadowman.orders.inventory;

import com.google.protobuf.TextFormat;
import com.shadowman.inventory.proto.StockReply;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * On startup, logs current stock for the SKUs in {@code inventory.diagnostic-skus}, which shows
 * whether the inventory service is reachable. A failed check is logged and never stops startup.
 */
@Component
public class InventoryDiagnostics {

    private static final Logger log = LoggerFactory.getLogger(InventoryDiagnostics.class);

    private final InventoryGateway inventory;
    private final String[] skus;

    public InventoryDiagnostics(InventoryGateway inventory, @Value("${inventory.diagnostic-skus:}") String[] skus) {
        this.inventory = inventory;
        this.skus = skus;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void logStock() {
        for (String sku : skus) {
            try {
                log.info("inventory stock: {}", stockLine(sku));
            } catch (RuntimeException e) {
                log.warn("inventory stock check for {} failed: {}", sku, e.toString());
            }
        }
    }

    String stockLine(String sku) {
        StockReply reply = StockReply.newBuilder()
                .setSku(sku)
                .setAvailable(inventory.availableStock(sku))
                .build();
        return TextFormat.shortDebugString(reply);
    }
}
