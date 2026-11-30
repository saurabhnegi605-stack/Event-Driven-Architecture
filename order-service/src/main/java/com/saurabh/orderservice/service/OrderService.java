package com.saurabh.orderservice.service;

import com.saurabh.orderservice.domain.Order;
import com.saurabh.orderservice.domain.OrderItem;
import com.saurabh.orderservice.domain.OrderStatus;
import com.saurabh.orderservice.dto.CreateOrderRequest;
import com.saurabh.orderservice.dto.OrderResponse;
import com.saurabh.orderservice.event.InventoryResultEvent;
import com.saurabh.orderservice.event.OrderCreatedEvent;
import com.saurabh.orderservice.exception.OrderNotFoundException;
import com.saurabh.orderservice.messaging.OrderEventPublisher;
import com.saurabh.orderservice.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final OrderEventPublisher eventPublisher;

    public OrderService(OrderRepository orderRepository, OrderEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.eventPublisher = eventPublisher;
    }

    public OrderResponse createOrder(CreateOrderRequest request) {
        Order order = new Order(request.customerEmail());
        request.items().forEach(i ->
                order.addItem(new OrderItem(i.sku(), i.quantity(), i.unitPrice())));

        Order saved = orderRepository.save(order);
        log.info("Order saved id={} status={} total={}", saved.getId(), saved.getStatus(), saved.getTotalAmount());

        eventPublisher.publishOrderCreated(OrderCreatedEvent.from(saved));
        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
        return OrderResponse.from(order);
    }

    @Transactional
    public void handleInventoryResult(InventoryResultEvent event) {
        Order order = orderRepository.findById(event.orderId()).orElse(null);
        if (order == null) {
            log.warn("Inventory result for unknown orderId={} eventId={}, ignoring", event.orderId(), event.eventId());
            return;
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            log.warn("Order {} is already {}, ignoring eventId={}", order.getId(), order.getStatus(), event.eventId());
            return;
        }

        if (event.status() == InventoryResultEvent.Status.RESERVED) {
            order.confirm();
            log.info("Order {} CONFIRMED", order.getId());
        } else {
            order.reject(event.reason());
            log.info("Order {} REJECTED reason={}", order.getId(), event.reason());
        }
        // no save() call needed: the entity is managed, so Hibernate flushes the change at commit
    }
}