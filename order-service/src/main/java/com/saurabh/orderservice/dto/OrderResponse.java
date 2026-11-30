package com.saurabh.orderservice.dto;

import com.saurabh.orderservice.domain.Order;
import com.saurabh.orderservice.domain.OrderItem;
import com.saurabh.orderservice.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        String customerEmail,
        OrderStatus status,
        String rejectionReason,
        BigDecimal totalAmount,
        LocalDateTime createdAt,
        List<Item> items
) {
    public record Item(String sku, int quantity, BigDecimal unitPrice) {
        static Item from(OrderItem item) {
            return new Item(item.getSku(), item.getQuantity(), item.getUnitPrice());
        }
    }

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getCustomerEmail(),
                order.getStatus(),
                order.getRejectionReason(),
                order.getTotalAmount(),
                order.getCreatedAt(),
                order.getItems().stream().map(Item::from).toList()
        );
    }
}