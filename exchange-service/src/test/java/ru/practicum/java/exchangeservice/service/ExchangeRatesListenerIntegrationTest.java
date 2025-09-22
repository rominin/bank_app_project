package ru.practicum.java.exchangeservice.service;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.ContainerTestUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ru.practicum.java.exchangeservice.dto.CurrencyRateDto;
import ru.practicum.java.exchangeservice.model.ExchangeRate;
import ru.practicum.java.exchangeservice.repo.ExchangeRateRepository;

import java.math.BigDecimal;
import java.time.Instant;

import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;

@SpringBootTest
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = { "exchange-rates" })
class ExchangeRatesListenerIntegrationTest {

    @Autowired
    EmbeddedKafkaBroker embeddedKafka;

    @MockitoBean
    ExchangeRateRepository repository;

    @Autowired
    private KafkaTemplate<String, CurrencyRateDto> kafkaTemplate;

    @Autowired
    KafkaListenerEndpointRegistry registry;

    @BeforeEach
    void setUp() {

        System.setProperty("spring.kafka.bootstrap-servers", embeddedKafka.getBrokersAsString());
        for (MessageListenerContainer container : registry.getListenerContainers()) {
            ContainerTestUtils.waitForAssignment(container, embeddedKafka.getPartitionsPerTopic());
        }
    }

    @Test
    void listener_consumesAndPersists() {
        CurrencyRateDto dto = CurrencyRateDto.builder()
                .from("USD").to("EUR").rate(new BigDecimal("0.93")).timestamp(Instant.now())
                .build();

        kafkaTemplate.send("exchange-rates", "USD->EUR", dto);

        await().atMost(10, SECONDS).untilAsserted(() ->
                verify(repository).save(argThat((ExchangeRate r) ->
                        r.getFrom().equals("USD") &&
                                r.getTo().equals("EUR") &&
                                r.getRate().compareTo(new BigDecimal("0.93")) == 0 &&
                                r.getTimestamp().equals(dto.getTimestamp())
                ))
        );
    }
}
