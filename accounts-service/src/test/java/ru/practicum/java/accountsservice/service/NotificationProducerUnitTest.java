package ru.practicum.java.accountsservice.service;

import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ru.practicum.java.accountsservice.dto.NotificationRequestDto;

import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;

@SpringBootTest(classes = NotificationProducer.class)
public class NotificationProducerUnitTest {

    @MockitoBean
    private KafkaTemplate<String, NotificationRequestDto> kafkaTemplate;

    @MockitoBean
    private MeterRegistry meterRegistry;

    @Autowired
    private NotificationProducer notificationProducer;

    @Test
    void send_buildsCorrectRecord_andCallsKafkaTemplate() {
        NotificationRequestDto dto = NotificationRequestDto.builder()
                .userId("10").userName("Alice").message("WITHDRAW 100.00 USD").build();

        doReturn(CompletableFuture.completedFuture(null))
                .when(kafkaTemplate).send(anyString(), anyString(), any());

        notificationProducer.send(dto);

        ArgumentCaptor<String> topicCap = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> keyCap = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<NotificationRequestDto> valueCap = ArgumentCaptor.forClass(NotificationRequestDto.class);

        verify(kafkaTemplate).send(topicCap.capture(), keyCap.capture(), valueCap.capture());

        assertThat(topicCap.getValue()).isEqualTo("notifications");
        assertThat(keyCap.getValue()).isEqualTo("10");
        assertThat(valueCap.getValue()).usingRecursiveComparison().isEqualTo(dto);

    }

}
