package com.saurabh.orderservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.saurabh.orderservice.domain.Order;
import com.saurabh.orderservice.domain.OrderItem;
import com.saurabh.orderservice.domain.OrderStatus;
import com.saurabh.orderservice.dto.CreateOrderRequest;
import com.saurabh.orderservice.dto.OrderItemRequest;
import com.saurabh.orderservice.dto.OrderResponse;
import com.saurabh.orderservice.event.InventoryResultEvent;
import com.saurabh.orderservice.event.OrderCreatedEvent;
import com.saurabh.orderservice.outbox.OutboxService;
import com.saurabh.orderservice.repository.OrderRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock OrderRepository orderRepository;
    @Mock OutboxService outboxService;

    OrderService service;

    @BeforeEach
    void setUp() {
        service = new OrderService(orderRepository, outboxService, "order-events");
    }

    private Order pendingOrder() {
        Order order = new Order("a@b.com");
        order.addItem(new OrderItem("MOUSE-001", 1, new BigDecimal("25.50")));
        ReflectionTestUtils.setField(order, "id", 1L);   // normally set by the database
        return order;
    }

    @Test
    void createOrderSavesPendingOrderAndQueuesOutboxEvent() {
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            ReflectionTestUtils.setField(o, "id", 1L);
            return o;
        });

        OrderResponse response = service.createOrder(new CreateOrderRequest("a@b.com",
                List.of(new OrderItemRequest("MOUSE-001", 2, new BigDecimal("25.50")))));

        assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.totalAmount()).isEqualByComparingTo("51.00");

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(outboxService).save(eq("order-events"), eq("1"), anyString(), eq("OrderCreated"), captor.capture());
        OrderCreatedEvent event = (OrderCreatedEvent) captor.getValue();
        assertThat(event.orderId()).isEqualTo(1L);
        assertThat(event.items()).hasSize(1);
        assertThat(event.items().get(0).quantity()).isEqualTo(2);
    }

    @Test
    void reservedResultConfirmsOrder() {
        Order order = pendingOrder();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        service.handleInventoryResult(new InventoryResultEvent("e1", 1L, InventoryResultEvent.Status.RESERVED, null));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void failedResultRejectsOrderWithReason() {
        Order order = pendingOrder();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        service.handleInventoryResult(new InventoryResultEvent("e2", 1L, InventoryResultEvent.Status.FAILED, "Out of stock"));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.REJECTED);
        assertThat(order.getRejectionReason()).isEqualTo("Out of stock");
    }

    @Test
    void ignoresResultForAlreadyFinishedOrder() {
        Order order = pendingOrder();
        order.confirm();
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        service.handleInventoryResult(new InventoryResultEvent("e3", 1L, InventoryResultEvent.Status.FAILED, "late"));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);   // unchanged
    }

    @Test
    void ignoresResultForUnknownOrder() {
        when(orderRepository.findById(999L)).thenReturn(Optional.empty());

        service.handleInventoryResult(new InventoryResultEvent("e4", 999L, InventoryResultEvent.Status.RESERVED, null));

        verifyNoInteractions(outboxService);
    }
}