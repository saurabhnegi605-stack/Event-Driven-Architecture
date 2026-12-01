package com.saurabh.notificationservice.event;

public record InventoryResultEvent(
        String eventId,
        Long orderId,
        String customerEmail,
        Status status,
        String reason
) {
    public enum Status {
        RESERVED, FAILED
    }
}