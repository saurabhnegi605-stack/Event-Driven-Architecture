package com.saurabh.inventoryservice.service;

import com.saurabh.inventoryservice.event.InventoryResultEvent;
import com.saurabh.inventoryservice.event.OrderCreatedEvent;
import com.saurabh.inventoryservice.repository.InventoryItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryItemRepository repository;

    public InventoryService(InventoryItemRepository repository) {
        this.repository = repository;
    }

    /**
     * Tries to reserve every item of the order. All or nothing.
     * Returns the result event; the caller publishes it AFTER this transaction commits.
     */
    @Transactional
    public InventoryResultEvent reserveStock(OrderCreatedEvent event) {
        for (OrderCreatedEvent.Item item : event.items()) {
            int updated = repository.reserve(item.sku(), item.quantity());
            if (updated == 0) {
                // undo reservations already made for earlier items of this order
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
                String reason = "Insufficient stock or unknown SKU: " + item.sku();
                log.warn("Reservation failed orderId={} reason={}", event.orderId(), reason);
                return InventoryResultEvent.failed(event.orderId(), event.customerEmail(), reason);
            }
        }
        log.info("Stock reserved for orderId={}", event.orderId());
        return InventoryResultEvent.reserved(event.orderId(), event.customerEmail());
    }
}