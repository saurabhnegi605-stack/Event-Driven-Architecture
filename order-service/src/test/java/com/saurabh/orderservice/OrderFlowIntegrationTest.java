package com.saurabh.orderservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.saurabh.orderservice.domain.OrderStatus;
import com.saurabh.orderservice.dto.CreateOrderRequest;
import com.saurabh.orderservice.dto.OrderItemRequest;
import com.saurabh.orderservice.dto.OrderResponse;
import com.saurabh.orderservice.event.InventoryResultEvent;
import com.saurabh.orderservice.support.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import org.springframework.http.MediaType;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.shaded.com.fasterxml.jackson.core.JsonProcessingException;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OrderFlowIntegrationTest extends AbstractIntegrationTest {

    @Value("${local.server.port}")
    private int port ;

    @Autowired
    KafkaTemplate<String, Object> kafkaTemplate;

    RestTestClient rest;

    @BeforeEach
    void setUp(){
        rest = RestTestClient.bindToServer()
                .baseUrl("http://localhost:"+ port).build();
    }
    private OrderResponse createOrder() {
        CreateOrderRequest request = new CreateOrderRequest("test@example.com",
                List.of(new OrderItemRequest("MOUSE-001", 1, new BigDecimal("25.50"))));
        OrderResponse body = rest.post()
                .uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(OrderResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        return body;
    }

    private OrderResponse getOrder(Long orderId) {
        OrderResponse body = rest.get()
                .uri("/api/orders/{id}", orderId)
                .exchange()
                .expectStatus().isOk()
                .expectBody(OrderResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        return body;    }

    private void sendInventoryResult(Long orderId, InventoryResultEvent.Status status, String reason) throws JsonProcessingException {
        InventoryResultEvent event =
                new InventoryResultEvent(UUID.randomUUID().toString(), orderId, status, reason);
        kafkaTemplate.send("inventory-events", String.valueOf(orderId), event).join();
    }

    @Test
    void createOrderStoresPendingOrderAndPublishesOrderCreatedThroughOutbox() {
        OrderResponse order = createOrder();
        assertThat(order.status()).isEqualTo(OrderStatus.PENDING);

        ConsumerRecord<String, String> record = awaitRecord("order-events",
                r -> String.valueOf(order.id()).equals(r.key()));

        assertThat(record.value()).startsWith("{");   // real JSON, not a quoted string
        assertThat(record.value()).contains("\"orderId\":" + order.id());
        assertThat(record.value()).contains("test@example.com");
    }

    @Test
    void reservedResultConfirmsOrder() throws JsonProcessingException {
        OrderResponse order = createOrder();

        sendInventoryResult(order.id(), InventoryResultEvent.Status.RESERVED, null);

        await().atMost(Duration.ofSeconds(20))
                .untilAsserted(() -> assertThat(getOrder(order.id()).status()).isEqualTo(OrderStatus.CONFIRMED));
    }

    @Test
    void failedResultRejectsOrderWithReason() throws JsonProcessingException {
        OrderResponse order = createOrder();

        sendInventoryResult(order.id(), InventoryResultEvent.Status.FAILED, "Insufficient stock");

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
            OrderResponse current = getOrder(order.id());
            assertThat(current.status()).isEqualTo(OrderStatus.REJECTED);
            assertThat(current.rejectionReason()).isEqualTo("Insufficient stock");
        });
    }

    @Test
    void invalidRequestReturns400() {
        CreateOrderRequest bad = new CreateOrderRequest("not-an-email", List.of());

        rest.post()
                .uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .body(bad)
                .exchange()
                .expectStatus().isBadRequest();
    }
}