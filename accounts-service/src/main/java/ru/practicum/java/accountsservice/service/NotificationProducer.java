package ru.practicum.java.accountsservice.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import ru.practicum.java.accountsservice.dto.NotificationRequestDto;
import ru.practicum.java.accountsservice.logging.LogContext;

@Service
@RequiredArgsConstructor
@Slf4j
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
        try (LogContext logContext = LogContext.of(
                "event", "notification_publish",
                "topic", TOPIC,
                "user_id", notification.getUserId(),
                "username", notification.getUserName())) {
            log.debug("Публикация уведомления");
            kafkaTemplate.send(TOPIC, notification.getUserId(), notification)
                    .whenComplete((result, exception) -> {
                        if (exception != null) {
                            MDC.put("result", "failed");
                            meterRegistry.counter(
                                    "notifications_delivery_failed_total",
                                    Tags.of("username", safe(notification.getUserName()))
                            ).increment();

                            log.error("Ошибка отправки уведомления: {}", exception.getMessage());
                        } else {
                            MDC.put("result", "success");
                            log.info("Уведомление отправлено");
                        }
                        MDC.clear();
                    });
        }
    }

    private static String safe(String v) {
        return v == null || v.isBlank() ? "unknown" : v;
    }

}
