package ru.practicum.java.exchangeservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class KafkaTopicsConfig {

    @Bean
    public NewTopic exchangeRatesTopic() {
        return new NewTopic("exchange-rates", 1, (short) 1);
    }

}
