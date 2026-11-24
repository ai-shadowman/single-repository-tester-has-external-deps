package com.shadowman.orders.service;

/** The inventory service refused to reserve an item. */
public class InsufficientStockException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String sku;
    private final String reason;

    public InsufficientStockException(String sku, String reason) {
        super("cannot reserve " + sku + ": " + reason);
        this.sku = sku;
        this.reason = reason;
    }

    public String getSku() {
        return sku;
    }

    public String getReason() {
        return reason;
    }
}
