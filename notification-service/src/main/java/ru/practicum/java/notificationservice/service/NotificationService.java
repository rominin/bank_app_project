package ru.practicum.java.notificationservice.service;

import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import ru.practicum.java.notificationservice.dto.NotificationRequest;
import ru.practicum.java.notificationservice.model.Notification;
import ru.practicum.java.notificationservice.repository.NotificationRepository;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;

    @Observed(
            name = "notifications.save",
            contextualName = "db-save-notification",
            lowCardinalityKeyValues = {"app", "notification-service"}
    )
    public void sendNotification(NotificationRequest request) {
        MDC.put("event", "notification_save_start");
        MDC.put("user_id", nz(request.getUserId()));
        MDC.put("user_name", nz(request.getUserName()));
        MDC.put("message_len", String.valueOf(request.getMessage() != null ? request.getMessage().length() : 0));

        try {
            Notification notification = Notification.builder()
                    .userName(request.getUserName())
                    .message(request.getMessage())
                    .createdAt(Instant.now())
                    .build();


            notificationRepository.save(notification);
            MDC.put("event", "notification_save_success");
            log.info("Notification has been sent for user {}: {}", request.getUserName(), request.getMessage());
        } catch (Exception e) {
            MDC.put("event", "notification_save_error");
            log.error("Ошибка сохранения нотификации в БД", e);
            throw e;
        } finally {
            MDC.remove("event");
            MDC.remove("user_id");
            MDC.remove("user_name");
            MDC.remove("message_len");
        }
    }

    private static String nz(String v) {
        return v == null ? "unknown" : v;
    }
}
