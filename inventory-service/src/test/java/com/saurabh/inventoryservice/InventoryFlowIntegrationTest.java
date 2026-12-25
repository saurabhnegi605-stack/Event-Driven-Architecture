package com.saurabh.inventoryservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.saurabh.inventoryservice.event.OrderCreatedEvent;
import com.saurabh.inventoryservice.outbox.OutboxEventRepository;
import com.saurabh.inventoryservice.repository.InventoryItemRepository;
import com.saurabh.inventoryservice.support.AbstractIntegrationTest;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;

@SpringBootTest
class InventoryFlowIntegrationTest extends AbstractIntegrationTest {

    private static final AtomicLong ORDER_IDS = new AtomicLong(1000);

    @Autowired InventoryItemRepository inventoryItems;
    @Autowired OutboxEventRepository outboxEvents;
    @Autowired KafkaTemplate<String, Object> kafkaTemplate;

    private int stock(String sku) {
        return inventoryItems.findAll().stream()
                .filter(i -> i.getSku().equals(sku))
                .findFirst().orElseThrow()
                .getAvailableQuantity();
    }

    private long sendOrder(String eventId, OrderCreatedEvent.Item... items) {
        long orderId = ORDER_IDS.incrementAndGet();
        send(eventId, orderId, items);
        return orderId;
    }

    private void send(String eventId, long orderId, OrderCreatedEvent.Item... items) {
        kafkaTemplate.send("order-events", String.valueOf(orderId),
                new OrderCreatedEvent(eventId, orderId, "test@example.com", List.of(items)));
    }

    private ConsumerRecord<String, String> awaitResult(long orderId) {
        return awaitRecord("inventory-events", r -> String.valueOf(orderId).equals(r.key()));
    }

    @Test
    void reservesStockAndPublishesReservedEvent() {
        int before = stock("MOUSE-001");

        long orderId = sendOrder(UUID.randomUUID().toString(), new OrderCreatedEvent.Item("MOUSE-001", 2));

        ConsumerRecord<String, String> result = awaitResult(orderId);
        assertThat(result.value()).contains("\"status\":\"RESERVED\"");
        assertThat(stock("MOUSE-001")).isEqualTo(before - 2);
    }

    @Test
    void failsAndKeepsAllStockWhenOneItemIsUnavailable() {
        int mouseBefore = stock("MOUSE-001");
        int laptopBefore = stock("LAPTOP-001");

        long orderId = sendOrder(UUID.randomUUID().toString(),
                new OrderCreatedEvent.Item("MOUSE-001", 1),
                new OrderCreatedEvent.Item("LAPTOP-001", 1000));

        ConsumerRecord<String, String> result = awaitResult(orderId);
        assertThat(result.value()).contains("\"status\":\"FAILED\"");
        assertThat(stock("MOUSE-001")).isEqualTo(mouseBefore);     // all-or-nothing
        assertThat(stock("LAPTOP-001")).isEqualTo(laptopBefore);
    }

    @Test
    void processesDuplicateEventOnlyOnce() {
        int before = stock("KEYBOARD-001");
        String eventId = UUID.randomUUID().toString();
        long orderId = ORDER_IDS.incrementAndGet();

        send(eventId, orderId, new OrderCreatedEvent.Item("KEYBOARD-001", 1));
        send(eventId, orderId, new OrderCreatedEvent.Item("KEYBOARD-001", 1));   // same eventId = duplicate

        awaitResult(orderId);
        // the stock must stay at before-1 for 3 seconds: the duplicate had no effect
        await().during(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(10))
                .until(() -> stock("KEYBOARD-001") == before - 1);

        long outboxRows = outboxEvents.findAll().stream()
                .filter(e -> e.getAggregateId().equals(String.valueOf(orderId)))
                .count();
        assertThat(outboxRows).isEqualTo(1);
    }
}