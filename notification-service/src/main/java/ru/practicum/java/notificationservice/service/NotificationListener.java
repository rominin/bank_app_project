package ru.practicum.java.notificationservice.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;
import ru.practicum.java.notificationservice.dto.NotificationRequest;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationListener {

    private final NotificationService notificationService;
    private final MeterRegistry registry;

    @Observed(
            name = "notifications.consume",
            contextualName = "kafka-consume-notification",
            lowCardinalityKeyValues = {"app", "notification-service", "topic", "notifications"}
    )
    @KafkaListener(topics = "notifications", groupId = "notification-service")
    public void onMessage(final NotificationRequest notification, Acknowledgment ack) {
        MDC.put("event", "notification_consume");
        MDC.put("user_id", nullSafe(notification.getUserId()));
        MDC.put("user_name", nullSafe(notification.getUserName()));

        try {
            log.info("Incoming notification for user: {}", notification.getUserName());
            notificationService.sendNotification(notification);
            registry.counter("notification_sent_total",
                    "userName", nullSafe(notification.getUserName())).increment();
            MDC.put("result", "success");
            log.info("Нотификация обработана успешно");
            ack.acknowledge();
        } catch (Exception e) {
            registry.counter("notification_send_failed_total",
                    "userName", notification != null ? nullSafe(notification.getUserName()) : "unknown").increment();

            MDC.put("result", "error");
            log.error("Error while processing notification, will be re-delivered", e);
        } finally {
            MDC.clear();
        }
    }

    private String nullSafe(String v) {
        return (v == null || v.isBlank()) ? "unknown" : v;
    }

}
