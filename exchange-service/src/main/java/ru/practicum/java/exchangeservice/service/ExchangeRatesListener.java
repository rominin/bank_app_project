package ru.practicum.java.exchangeservice.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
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
        String from = event.getFrom();
        String to = event.getTo();

        try {
            MDC.put("event", "exchange_rate_received");
            MDC.put("topic", "exchange-rates");
            MDC.put("from", from);
            MDC.put("to", to);

            log.info("Получен курс: {} → {} = {}", from, to, event.getRate());
            exchangeService.save(event);
            meterRegistry.counter("exchange_rates_updates_total",
                    "from", from,
                    "to", to
            ).increment();

            MDC.put("event", "exchange_rate_saved");
            log.info("Курс сохранён");
        } catch (Exception e) {
            MDC.put("event", "exchange_rate_error");
            log.error("Ошибка обработки курса {}->{}", from, to, e);
            meterRegistry.counter("exchange_rates_consume_errors_total").increment();
        } finally {
            MDC.clear();
        }
    }

}
