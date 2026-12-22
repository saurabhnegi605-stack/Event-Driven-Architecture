package com.saurabh.inventoryservice.service;

import com.saurabh.inventoryservice.domain.ProcessedEvent;
import com.saurabh.inventoryservice.event.InventoryResultEvent;
import com.saurabh.inventoryservice.event.OrderCreatedEvent;
import com.saurabh.inventoryservice.repository.InventoryItemRepository;
import com.saurabh.inventoryservice.repository.ProcessedEventRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryItemRepository repository;
    private final ProcessedEventRepository processedEventRepository;

    public InventoryService(InventoryItemRepository repository,
                            ProcessedEventRepository processedEventRepository) {
        this.repository = repository;
        this.processedEventRepository = processedEventRepository;
    }

    /**
     * Idempotent: the same eventId is processed only once.
     * The "processed" marker and the stock changes commit (or roll back) together.
     *
     * @return the result event to publish, or empty if this event was already processed
     */
    @Transactional
    public Optional<InventoryResultEvent> reserveStock(OrderCreatedEvent event) {
        if (processedEventRepository.existsByEventId(event.eventId())) {
            log.warn("Duplicate event eventId={} orderId={}, skipping", event.eventId(), event.orderId());
            return Optional.empty();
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
                return Optional.of(InventoryResultEvent.failed(event.orderId(), event.customerEmail(), reason));
            }
            reserved.add(item);
        }
        log.info("Stock reserved for orderId={}", event.orderId());
        return Optional.of(InventoryResultEvent.reserved(event.orderId(), event.customerEmail()));
    }
}