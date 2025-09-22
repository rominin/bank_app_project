package ru.practicum.java.transferservice.service;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.ActiveProfiles;
import ru.practicum.java.transferservice.dto.NotificationRequestDto;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 3, topics = {"notifications"})
public class NotificationProducerIntegrationTest {

    @Autowired
    private EmbeddedKafkaBroker broker;

    @Autowired
    private NotificationProducer producer;

    @Test
    void send_writesJsonToKafka() {
        NotificationRequestDto dto = NotificationRequestDto.builder()
                .userId("10").userName("Alice").message("WITHDRAW 100.00 USD").build();
        producer.send(dto);

        Map<String, Object> props = KafkaTestUtils.consumerProps("test-consumer", "false", broker);
        props.put(org.apache.kafka.clients.consumer.ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(org.apache.kafka.clients.consumer.ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, JsonDeserializer.class);
        props.put(JsonDeserializer.VALUE_DEFAULT_TYPE, NotificationRequestDto.class.getName());
        props.put(JsonDeserializer.TRUSTED_PACKAGES, "*");
        props.put(org.apache.kafka.clients.consumer.ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        ConsumerFactory<String, NotificationRequestDto> cf = new DefaultKafkaConsumerFactory<>(props);
        try (var consumer = cf.createConsumer()) {
            broker.consumeFromAnEmbeddedTopic(consumer, "notifications");

            ConsumerRecord<String, NotificationRequestDto> rec =
                    KafkaTestUtils.getSingleRecord(consumer, "notifications", Duration.ofSeconds(10));

            assertThat(rec.key()).isEqualTo("10");
            assertThat(rec.value()).usingRecursiveComparison().isEqualTo(dto);
        }
    }

}
