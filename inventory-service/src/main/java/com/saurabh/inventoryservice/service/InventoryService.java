package com.saurabh.inventoryservice.service;

import com.saurabh.inventoryservice.domain.ProcessedEvent;
import com.saurabh.inventoryservice.event.InventoryResultEvent;
import com.saurabh.inventoryservice.event.OrderCreatedEvent;
import com.saurabh.inventoryservice.outbox.OutboxService;
import com.saurabh.inventoryservice.repository.InventoryItemRepository;
import com.saurabh.inventoryservice.repository.ProcessedEventRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryItemRepository repository;
    private final ProcessedEventRepository processedEventRepository;
    private final OutboxService outboxService;
    private final String inventoryEventsTopic;

    public InventoryService(InventoryItemRepository repository,
                            ProcessedEventRepository processedEventRepository,
                            OutboxService outboxService,
                            @Value("${app.kafka.topics.inventory-events}") String inventoryEventsTopic) {
        this.repository = repository;
        this.processedEventRepository = processedEventRepository;
        this.outboxService = outboxService;
        this.inventoryEventsTopic = inventoryEventsTopic;
    }

    /**
     * One transaction: processed-event marker + stock changes + outbox row.
     * A duplicate event is skipped and writes nothing.
     */
    @Transactional
    public void reserveStock(OrderCreatedEvent event) {
        if (processedEventRepository.existsByEventId(event.eventId())) {
            log.warn("Duplicate event eventId={} orderId={}, skipping", event.eventId(), event.orderId());
            return;
        }
        // The unique constraint is the safety net if two threads ever race here.
        processedEventRepository.save(new ProcessedEvent(event.eventId()));

        List<OrderCreatedEvent.Item> reserved = new ArrayList<>();
        for (OrderCreatedEvent.Item item : event.items()) {
            int updated = repository.reserve(item.sku(), item.quantity());
            if (updated == 0) {
                // all or nothing: put back what we already took for earlier items
                reserved.forEach(r -> repository.release(r.sku(), r.quantity()));
                String reason = "Insufficient stock or unknown SKU: " + item.sku();
                log.warn("Reservation failed orderId={} reason={}", event.orderId(), reason);
                queue(InventoryResultEvent.failed(event.orderId(), event.customerEmail(), reason), "InventoryFailed");
                return;
            }
            reserved.add(item);
        }
        log.info("Stock reserved for orderId={}", event.orderId());
        queue(InventoryResultEvent.reserved(event.orderId(), event.customerEmail()), "InventoryReserved");
    }

    private void queue(InventoryResultEvent result, String eventType) {
        outboxService.save(inventoryEventsTopic, String.valueOf(result.orderId()),
                result.eventId(), eventType, result);
    }
}