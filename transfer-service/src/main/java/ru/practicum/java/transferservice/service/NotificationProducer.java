package ru.practicum.java.transferservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import ru.practicum.java.transferservice.dto.NotificationRequestDto;

@Service
@RequiredArgsConstructor
public class NotificationProducer {

    private static final String TOPIC = "notifications";
    private final KafkaTemplate<String, NotificationRequestDto> kafkaTemplate;

    public void send(NotificationRequestDto notification) {
        kafkaTemplate.send(TOPIC, notification.getUserId(), notification)
                .whenComplete((result, exception) -> {
                    if (exception != null) {
                        System.err.println("Не получилось отправить: " + exception.getMessage());
                    }
                });
    }

}
