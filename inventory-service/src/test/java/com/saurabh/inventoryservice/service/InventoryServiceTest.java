package com.saurabh.inventoryservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.saurabh.inventoryservice.domain.ProcessedEvent;
import com.saurabh.inventoryservice.event.InventoryResultEvent;
import com.saurabh.inventoryservice.event.OrderCreatedEvent;
import com.saurabh.inventoryservice.outbox.OutboxService;
import com.saurabh.inventoryservice.repository.InventoryItemRepository;
import com.saurabh.inventoryservice.repository.ProcessedEventRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock InventoryItemRepository repository;
    @Mock ProcessedEventRepository processedEventRepository;
    @Mock OutboxService outboxService;

    InventoryService service;

    @BeforeEach
    void setUp() {
        service = new InventoryService(repository, processedEventRepository, outboxService, "inventory-events");
    }

    private OrderCreatedEvent event(OrderCreatedEvent.Item... items) {
        return new OrderCreatedEvent("evt-1", 42L, "a@b.com", List.of(items));
    }

    @Test
    void reservesAllItemsAndQueuesReservedEvent() {
        when(repository.reserve("MOUSE-001", 2)).thenReturn(1);
        when(repository.reserve("LAPTOP-001", 1)).thenReturn(1);

        service.reserveStock(event(
                new OrderCreatedEvent.Item("MOUSE-001", 2),
                new OrderCreatedEvent.Item("LAPTOP-001", 1)));

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(outboxService).save(eq("inventory-events"), eq("42"), anyString(),
                eq("InventoryReserved"), captor.capture());
        assertThat(((InventoryResultEvent) captor.getValue()).status())
                .isEqualTo(InventoryResultEvent.Status.RESERVED);
        verify(repository, never()).release(anyString(), anyInt());
        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }

    @Test
    void failsAndReleasesEarlierItemsWhenLaterItemHasNoStock() {
        when(repository.reserve("MOUSE-001", 1)).thenReturn(1);
        when(repository.reserve("LAPTOP-001", 1000)).thenReturn(0);

        service.reserveStock(event(
                new OrderCreatedEvent.Item("MOUSE-001", 1),
                new OrderCreatedEvent.Item("LAPTOP-001", 1000)));

        verify(repository).release("MOUSE-001", 1);   // all-or-nothing compensation
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(outboxService).save(eq("inventory-events"), eq("42"), anyString(),
                eq("InventoryFailed"), captor.capture());
        InventoryResultEvent result = (InventoryResultEvent) captor.getValue();
        assertThat(result.status()).isEqualTo(InventoryResultEvent.Status.FAILED);
        assertThat(result.reason()).contains("LAPTOP-001");
    }

    @Test
    void skipsDuplicateEvent() {
        when(processedEventRepository.existsByEventId("evt-1")).thenReturn(true);

        service.reserveStock(event(new OrderCreatedEvent.Item("MOUSE-001", 1)));

        verifyNoInteractions(repository, outboxService);
        verify(processedEventRepository, never()).save(any());
    }
}