package com.shadowman.orders.domain;

/** One order line: a SKU, how many, and the unit price in cents. */
public final class OrderItem {

    private final String sku;
    private final int quantity;
    private final long unitPriceCents;

    public OrderItem(String sku, int quantity, long unitPriceCents) {
        this.sku = sku;
        this.quantity = quantity;
        this.unitPriceCents = unitPriceCents;
    }

    public String getSku() {
        return sku;
    }

    public int getQuantity() {
        return quantity;
    }

    public long getUnitPriceCents() {
        return unitPriceCents;
    }

    public long getLineTotalCents() {
        return Math.multiplyExact(quantity, unitPriceCents);
    }
}
