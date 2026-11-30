package com.saurabh.inventoryservice.messaging;

import com.saurabh.inventoryservice.event.InventoryResultEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class InventoryEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(InventoryEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String inventoryEventsTopic;

    public InventoryEventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                                   @Value("${app.kafka.topics.inventory-events}") String inventoryEventsTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.inventoryEventsTopic = inventoryEventsTopic;
    }

    public void publish(InventoryResultEvent event) {
        kafkaTemplate.send(inventoryEventsTopic, String.valueOf(event.orderId()), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish {} for orderId={}", event.status(), event.orderId(), ex);
                    } else {
                        log.info("Published {} orderId={} partition={} offset={}",
                                event.status(), event.orderId(),
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });
    }
}