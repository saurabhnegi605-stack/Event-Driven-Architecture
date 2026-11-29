package com.saurabh.orderservice.event;

import com.saurabh.orderservice.domain.Order;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderCreatedEvent(
        String eventId,
        Long orderId,
        String customerEmail,
        List<Item> items,
        BigDecimal totalAmount,
        Instant occurredAt
) {
    public record Item(String sku, int quantity) {
    }

    public static OrderCreatedEvent from(Order order) {
        return new OrderCreatedEvent(
                UUID.randomUUID().toString(),
                order.getId(),
                order.getCustomerEmail(),
                order.getItems().stream()
                        .map(i -> new Item(i.getSku(), i.getQuantity()))
                        .toList(),
                order.getTotalAmount(),
                Instant.now()
        );
    }
}