package com.saurabh.orderservice.event;

public record InventoryResultEvent(
        String eventId,
        Long orderId,
        Status status,
        String reason
) {
    public enum Status {
        RESERVED, FAILED
    }
}