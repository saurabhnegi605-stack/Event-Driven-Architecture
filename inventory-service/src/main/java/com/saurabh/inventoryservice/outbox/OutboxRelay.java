package com.saurabh.inventoryservice.outbox;

import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository repository;
    private final DefaultKafkaProducerFactory<String, String> producerFactory;
    private final KafkaTemplate<String, String> template;

    public OutboxRelay(OutboxEventRepository repository,
                       @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers) {
        this.repository = repository;

        Map<String, Object> config = new HashMap<>();
        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ProducerConfig.ACKS_CONFIG, "all");
        config.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        // If Kafka is down, fail fast (default is 60s) so the poller is not stuck
        config.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, 5000);

        this.producerFactory = new DefaultKafkaProducerFactory<>(config, new StringSerializer(), new StringSerializer());
        this.template = new KafkaTemplate<>(producerFactory);
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:1000}")
    public void publishPending() {
        List<OutboxEvent> pending = repository.findTop50ByPublishedAtIsNullOrderByIdAsc();
        for (OutboxEvent event : pending) {
            try {
                var result = template.send(event.getTopic(), event.getAggregateId(), event.getPayload())
                        .get(10, TimeUnit.SECONDS);
                repository.markPublished(event.getId(), LocalDateTime.now());
                log.info("Outbox published {} key={} eventId={} partition={} offset={}",
                        event.getEventType(), event.getAggregateId(), event.getEventId(),
                        result.getRecordMetadata().partition(), result.getRecordMetadata().offset());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                // Stop here and retry on the next tick. Skipping ahead would break ordering.
                log.warn("Outbox publish failed for outboxId={} ({}), will retry", event.getId(), e.toString());
                return;
            }
        }
    }

    @PreDestroy
    void close() {
        producerFactory.destroy();
    }
}