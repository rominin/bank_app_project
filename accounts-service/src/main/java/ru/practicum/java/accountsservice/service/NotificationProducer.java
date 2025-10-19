package ru.practicum.java.accountsservice.service;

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

    @Observed(
            name = "notifications.publish",
            contextualName = "notification-send",
            lowCardinalityKeyValues = {"topic", "notifications"}
    )
    public void send(NotificationRequestDto notification) {
        kafkaTemplate.send(TOPIC, notification.getUserId(), notification)
                .whenComplete((result, exception) -> {
                    if (exception != null) {
                        System.err.println("Не получилось отправить: " + exception.getMessage());
                    }
                });
    }

}
