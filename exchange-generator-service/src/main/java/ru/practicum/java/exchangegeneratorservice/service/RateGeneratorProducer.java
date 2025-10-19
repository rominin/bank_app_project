package ru.practicum.java.exchangegeneratorservice.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import ru.practicum.java.exchangegeneratorservice.dto.CurrencyRateDto;

@Service
@RequiredArgsConstructor
public class RateGeneratorProducer {

    private static final String TOPIC = "exchange-rates";
    private static final String KEY = "RATES_STREAM";

    private final KafkaTemplate<String, CurrencyRateDto> kafkaTemplate;
    private final MeterRegistry registry;

    private void incPublishError(String from, String to) {
        Counter.builder("rates_publish_errors_total")
                .tags(Tags.of("from", from, "to", to))
                .register(registry)
                .increment();
    }

    @Observed(name = "rates.publish", contextualName = "publish-rate",
            lowCardinalityKeyValues = {"topic", "exchange-rates"})
    public void publish(CurrencyRateDto rate) {
        kafkaTemplate.send(TOPIC, KEY, rate).whenComplete((result, exception) -> {
            if (exception != null) {
                incPublishError(rate.getFrom(), rate.getTo());
                System.err.println("Не удалось отправить курс %s->%s: %s"
                        .formatted(rate.getFrom(), rate.getTo(), exception.getMessage()));
            }
        });
    }

}
