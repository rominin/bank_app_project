package ru.practicum.java.cashservice.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import ru.practicum.java.cashservice.dto.NotificationRequestDto;

@Service
@RequiredArgsConstructor
public class NotificationProducer {

    private static final String TOPIC = "notifications";
    private final KafkaTemplate<String, NotificationRequestDto> kafkaTemplate;
    private final MeterRegistry meterRegistry;

    @Observed(
            name = "notifications.publish",
            contextualName = "notification-send",
            lowCardinalityKeyValues = {"topic", "notifications"}
    )
    public void send(NotificationRequestDto notification) {
        kafkaTemplate.send(TOPIC, notification.getUserId(), notification)
                .whenComplete((result, exception) -> {
                    if (exception != null) {
                        incDeliveryFailed(notification.getUserName());
                        System.err.println("Не получилось отправить: " + exception.getMessage());
                    }
                });
    }

    private void incDeliveryFailed(String username) {
        Counter.builder("notifications_delivery_failed_total")
                .description("Failed notification deliveries")
                .tag("application", "cash-service")
                .tag("username", username == null ? "unknown" : username)
                .register(meterRegistry)
                .increment();
    }


}
