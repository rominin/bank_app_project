package ru.practicum.java.transferservice.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import ru.practicum.java.transferservice.dto.NotificationRequestDto;

@Service
@RequiredArgsConstructor
@Slf4j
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
        MDC.put("event", "notification_publish");
        try {
            kafkaTemplate.send(TOPIC, notification.getUserId(), notification)
                    .whenComplete((result, exception) -> {
                        if (exception != null) {
                            log.error("Kafka publish error: {}", exception.getMessage());
                            registry.counter("transfer_notification_publish_errors_total",
                                    "topic", TOPIC,
                                    "userId", notification.getUserId() == null ? "unknown" : notification.getUserId()
                            ).increment();
                        } else {
                            log.info("Kafka publish success");
                        }
                    });
        } finally {
            MDC.remove("event");
        }
    }

}
