package com.saurabh.inventoryservice.outbox;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableScheduling
public class OutboxConfig {
    @Bean
    public ObjectMapper objectMapper(){
        return new ObjectMapper() ;
    }
}