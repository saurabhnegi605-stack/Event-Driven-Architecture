package com.saurabh.notificationservice.messaging;

import com.saurabh.notificationservice.event.InventoryResultEvent;
import com.saurabh.notificationservice.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class InventoryEventListener {

    private static final Logger log = LoggerFactory.getLogger(InventoryEventListener.class);

    private final NotificationService notificationService;

    public InventoryEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @KafkaListener(topics = "${app.kafka.topics.inventory-events}", groupId = "notification-service")
    public void onInventoryResult(InventoryResultEvent event) {
        log.info("Received inventory result orderId={} status={} eventId={}",
                event.orderId(), event.status(), event.eventId());
        notificationService.handleInventoryResult(event);
    }
}