package com.saurabh.orderservice.outbox;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

@Service
public class OutboxService {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper ;

    public OutboxService(OutboxEventRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper ;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void save(String topic, String key, String eventId, String eventType, Object event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            repository.save(new OutboxEvent(eventId, key, topic, eventType, payload));
        } catch (JacksonException e) {
            throw new IllegalStateException("Could not serialize " + eventType, e);
        }
    }
}