package com.saurabh.inventoryservice.event;

import java.time.Instant;
import java.util.UUID;

public record InventoryResultEvent(
        String eventId,
        Long orderId,
        String customerEmail,
        Status status,
        String reason,
        Instant occurredAt
) {
    public enum Status {
        RESERVED, FAILED
    }

    public static InventoryResultEvent reserved(Long orderId, String customerEmail) {
        return new InventoryResultEvent(UUID.randomUUID().toString(), orderId, customerEmail,
                Status.RESERVED, null, Instant.now());
    }

    public static InventoryResultEvent failed(Long orderId, String customerEmail, String reason) {
        return new InventoryResultEvent(UUID.randomUUID().toString(), orderId, customerEmail,
                Status.FAILED, reason, Instant.now());
    }
}