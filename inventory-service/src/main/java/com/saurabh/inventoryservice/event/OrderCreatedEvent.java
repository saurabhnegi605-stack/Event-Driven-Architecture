package com.saurabh.inventoryservice.event;

import java.util.List;

public record OrderCreatedEvent(
        String eventId,
        Long orderId,
        String customerEmail,
        List<Item> items
) {
    public record Item(String sku, int quantity) {
    }
}