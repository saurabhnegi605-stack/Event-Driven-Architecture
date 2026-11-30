package com.saurabh.orderservice.messaging;

import com.saurabh.orderservice.event.InventoryResultEvent;
import com.saurabh.orderservice.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class InventoryEventListener {

    private static final Logger log = LoggerFactory.getLogger(InventoryEventListener.class);

    private final OrderService orderService;

    public InventoryEventListener(OrderService orderService) {
        this.orderService = orderService;
    }

    @KafkaListener(topics = "${app.kafka.topics.inventory-events}", groupId = "order-service")
    public void onInventoryResult(InventoryResultEvent event) {
        log.info("Received inventory result orderId={} status={} eventId={}",
                event.orderId(), event.status(), event.eventId());
        orderService.handleInventoryResult(event);
    }
}