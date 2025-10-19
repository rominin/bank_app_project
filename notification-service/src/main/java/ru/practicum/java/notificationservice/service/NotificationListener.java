package ru.practicum.java.notificationservice.service;

import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;
import ru.practicum.java.notificationservice.dto.NotificationRequest;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationListener {

    private final NotificationService notificationService;

    @Observed(
            name = "notifications.consume",
            contextualName = "kafka-consume-notification",
            lowCardinalityKeyValues = {"app", "notification-service", "topic", "notifications"}
    )
    @KafkaListener(topics = "notifications", groupId = "notification-service")
    public void onMessage(final NotificationRequest notification, Acknowledgment ack) {
        try {
            log.info("Incoming notification for user: {}", notification.getUserName());
            notificationService.sendNotification(notification);
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error while processing notification, will be re-delivered", e);
        }
    }

}
