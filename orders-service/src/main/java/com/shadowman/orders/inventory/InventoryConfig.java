package com.shadowman.orders.inventory;

import com.shadowman.inventory.client.InventoryClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InventoryConfig {

    private static final Logger log = LoggerFactory.getLogger(InventoryConfig.class);

    /** Spring closes the client (and its channel) on shutdown, as it is AutoCloseable. */
    @Bean
    public InventoryClient inventoryClient(
            @Value("${inventory.host}") String host,
            @Value("${inventory.port}") int port,
            @Value("${inventory.deadline-millis}") long deadlineMillis,
            @Value("${inventory.plaintext:false}") boolean plaintext) {
        if (plaintext) {
            log.warn("inventory channel to {}:{} is plaintext; use only on a trusted network", host, port);
        }
        return new InventoryClient(host, port, deadlineMillis, plaintext);
    }
}
