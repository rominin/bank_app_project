package ru.practicum.java.exchangeservice.service;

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

    @Observed(
            name = "rates.consume",
            contextualName = "consume-rate",
            lowCardinalityKeyValues = {"topic", "exchange-rates"}
    )
    @KafkaListener(topics = "exchange-rates", groupId = "exchange-service", concurrency = "1")
    public void onExchangeRate(CurrencyRateDto event) {
        log.info("Сохраняется курс: {} → {} = {}", event.getFrom(), event.getTo(), event.getRate());
        exchangeService.save(event);
    }

}
