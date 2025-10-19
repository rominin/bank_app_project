package ru.practicum.java.exchangegeneratorservice.service;

import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.kafka.core.KafkaTemplate;
import ru.practicum.java.exchangegeneratorservice.dto.CurrencyRateDto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@SpringBootTest(classes = RateGeneratorProducer.class)
class RateGeneratorProducerUnitTest {

    @MockitoBean
    KafkaTemplate<String, CurrencyRateDto> kafkaTemplate;
    @MockitoBean
    MeterRegistry meterRegistry;

    @Autowired
    RateGeneratorProducer producer;

    @Test
    void publish_sendsToProperTopicAndKey() {
        CurrencyRateDto dto = CurrencyRateDto.builder()
                .from("USD").to("EUR").rate(new BigDecimal("0.93")).timestamp(Instant.now())
                .build();


        doReturn(CompletableFuture.completedFuture(null))
                .when(kafkaTemplate).send(anyString(), anyString(), any());

        producer.publish(dto);

        ArgumentCaptor<String> topicCap = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> keyCap = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<CurrencyRateDto> valueCap = ArgumentCaptor.forClass(CurrencyRateDto.class);

        verify(kafkaTemplate).send(topicCap.capture(), keyCap.capture(), valueCap.capture());

        assertThat(topicCap.getValue()).isEqualTo("exchange-rates");
        assertThat(keyCap.getValue()).isEqualTo("RATES_STREAM");
        assertThat(valueCap.getValue()).usingRecursiveComparison().isEqualTo(dto);
    }
}
