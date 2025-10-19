package ru.practicum.java.accountsservice.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import ru.practicum.java.accountsservice.dto.NotificationRequestDto;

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
                        meterRegistry.counter(
                                "notifications_delivery_failed_total",
                                Tags.of("username", safe(notification.getUserName()))
                        ).increment();

                        System.err.println("Не получилось отправить: " + exception.getMessage());
                    }
                });
    }

    private static String safe(String v) {
        return v == null || v.isBlank() ? "unknown" : v;
    }

}
