package ru.practicum.java.exchangeservice.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.practicum.java.exchangeservice.dto.CurrencyRateDto;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExchangeRatesListener {

    private final ExchangeService exchangeService;
    private final MeterRegistry meterRegistry;

    @Observed(
            name = "rates.consume",
            contextualName = "consume-rate",
            lowCardinalityKeyValues = {"topic", "exchange-rates"}
    )
    @KafkaListener(topics = "exchange-rates", groupId = "exchange-service", concurrency = "1")
    public void onExchangeRate(CurrencyRateDto event) {
        try {
            log.info("Сохраняется курс: {} → {} = {}", event.getFrom(), event.getTo(), event.getRate());
            exchangeService.save(event);
            meterRegistry.counter("exchange_rates_updates_total",
                    "from", event.getFrom(),
                    "to", event.getTo()
            ).increment();
        } catch (Exception e) {
            log.error("Ошибка обработки курса {}->{}", event.getFrom(), event.getTo(), e);
            meterRegistry.counter("exchange_rates_consume_errors_total").increment();
        }
    }

}
