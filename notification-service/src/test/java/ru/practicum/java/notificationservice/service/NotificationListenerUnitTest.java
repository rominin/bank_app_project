package ru.practicum.java.notificationservice.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ru.practicum.java.notificationservice.dto.NotificationRequest;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(classes = NotificationListener.class)
public class NotificationListenerUnitTest {

    @MockitoBean
    private NotificationService notificationService;

    @MockitoBean
    private Acknowledgment acknowledgment;

    @Autowired
    private NotificationListener notificationListener;

    @Test
    void handleMessageAndAck() {
        NotificationRequest request = new NotificationRequest("userId", "userName", "message");

        notificationListener.onMessage(request, acknowledgment);

        verify(notificationService, times(1)).sendNotification(request);
        verify(acknowledgment, times(1)).acknowledge();

    }

}
