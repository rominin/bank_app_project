package ru.practicum.java.transferservice.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import ru.practicum.java.transferservice.dto.NotificationRequestDto;

@Service
@RequiredArgsConstructor
public class NotificationProducer {

    private static final String TOPIC = "notifications";
    private final KafkaTemplate<String, NotificationRequestDto> kafkaTemplate;
    private final MeterRegistry registry;

    @Observed(
            name = "notifications.publish",
            contextualName = "notification-send",
            lowCardinalityKeyValues = {"topic", "notifications"}
    )
    public void send(NotificationRequestDto notification) {
        kafkaTemplate.send(TOPIC, notification.getUserId(), notification)
                .whenComplete((result, exception) -> {
                    if (exception != null) {
                        registry.counter("transfer_notification_publish_errors_total",
                                "topic", TOPIC,
                                "userId", notification.getUserId() == null ? "unknown" : notification.getUserId()
                        ).increment();
                        System.err.println("Не получилось отправить: " + exception.getMessage());
                    }
                });
    }

}
