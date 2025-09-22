package ru.practicum.java.notificationservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class KafkaTopicsConfig {

    @Bean
    public NewTopic notificationsTopic() {
        return new NewTopic("notifications", 3, (short) 1);
    }

}
