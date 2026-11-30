package com.saurabh.inventoryservice.messaging;

import com.saurabh.inventoryservice.event.InventoryResultEvent;
import com.saurabh.inventoryservice.event.OrderCreatedEvent;
import com.saurabh.inventoryservice.service.InventoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderEventListener {

    private static final Logger log = LoggerFactory.getLogger(OrderEventListener.class);

    private final InventoryService inventoryService;
    private final InventoryEventPublisher publisher;

    public OrderEventListener(InventoryService inventoryService, InventoryEventPublisher publisher) {
        this.inventoryService = inventoryService;
        this.publisher = publisher;
    }

    @KafkaListener(topics = "${app.kafka.topics.order-events}", groupId = "inventory-service")
    public void onOrderCreated(OrderCreatedEvent event) {
        log.info("Received OrderCreated orderId={} eventId={}", event.orderId(), event.eventId());
        InventoryResultEvent result = inventoryService.reserveStock(event);
        publisher.publish(result);
    }
}