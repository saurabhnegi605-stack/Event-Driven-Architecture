package com.saurabh.notificationservice;

import com.saurabh.notificationservice.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class NotificationServiceApplicationTests extends AbstractIntegrationTest {

    @Test
    void contextLoads() {
        // Passing means: Flyway migrations applied, JPA schema validation passed, Kafka config is valid.
    }
}