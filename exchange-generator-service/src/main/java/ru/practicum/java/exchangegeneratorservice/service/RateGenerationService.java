package ru.practicum.java.exchangegeneratorservice.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import ru.practicum.java.exchangegeneratorservice.config.CurrencyProperties;
import ru.practicum.java.exchangegeneratorservice.dto.CurrencyRateDto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
@Slf4j
public class RateGenerationService {

    private final CurrencyProperties properties;
    private final RateGeneratorProducer rateGeneratorProducer;
    private final MeterRegistry registry;

    private final Map<String, AtomicLong> lastUpdate = new ConcurrentHashMap<>();

    private void markGenerated(String from, String to, Instant ts) {
        Tags tags = Tags.of("from", from, "to", to);
        Counter.builder("rates_generated_total").tags(tags).register(registry).increment();

        String key = from + "_" + to;
        lastUpdate.computeIfAbsent(key, k -> {
            AtomicLong ref = new AtomicLong(ts.getEpochSecond());
            registry.gauge("rates_last_update_seconds", tags, ref, AtomicLong::get);
            return ref;
        }).set(ts.getEpochSecond());
    }

    @Observed(name = "rates.generate", contextualName = "generate-rates",
            lowCardinalityKeyValues = {"component", "exchange-generator"})
    @Scheduled(fixedRate = 10000)
    public void generateRates() {
        MDC.put("event", "rates_generate_tick");
        try {
            List<String> currencies = properties.getPairs();

            Map<String, CurrencyProperties.Range> rangeMap = properties.getRange();
            Instant now = Instant.now();

            Map<String, BigDecimal> currencyToRub = new HashMap<>();

            generateRubPairs(currencies, rangeMap, currencyToRub, now);
            generateCrossPairs(currencies, currencyToRub, now);
            log.info("Генерация курса завершена: {} базовых валют", currencies.size());
        } finally {
            MDC.clear();
        }
    }

    private void generateRubPairs(List<String> currencies, Map<String, CurrencyProperties.Range> rangeMap, Map<String, BigDecimal> currencyToRub, Instant now) {
        for (String currency : currencies) {
            CurrencyProperties.Range range = rangeMap.get(currency);
            double rubRate = getRandom(range.getMin(), range.getMax());

            BigDecimal rateDecimal = BigDecimal.valueOf(rubRate).setScale(10, RoundingMode.HALF_UP);
            currencyToRub.put(currency, rateDecimal);


            send(currency, "RUB", rateDecimal, now);


            BigDecimal inverse = BigDecimal.ONE.divide(rateDecimal, 10, RoundingMode.HALF_UP);
            send("RUB", currency, inverse, now);
        }
    }

    private void generateCrossPairs(List<String> currencies, Map<String, BigDecimal> currencyToRub, Instant now) {
        for (String from : currencies) {
            for (String to : currencies) {
                if (!from.equals(to)) {
                    BigDecimal fromToRub = currencyToRub.get(from);
                    BigDecimal toToRub = currencyToRub.get(to);

                    BigDecimal cross = fromToRub.divide(toToRub, 10, RoundingMode.HALF_UP);
                    send(from, to, cross, now);
                }
            }
        }
    }

    private void send(String from, String to, BigDecimal rate, Instant timestamp) {
        MDC.put("event", "rate_generated");
        MDC.put("from", from);
        MDC.put("to", to);
        MDC.put("rate", rate.toPlainString());

        try {
            CurrencyRateDto dto = CurrencyRateDto.builder()
                    .from(from)
                    .to(to)
                    .rate(rate)
                    .timestamp(timestamp)
                    .build();


            markGenerated(from, to, timestamp);
            log.info("Сгенерирован курс {}→{} = {}", from, to, rate);

            rateGeneratorProducer.publish(dto);
        } finally {
            MDC.remove("event");
            MDC.remove("from");
            MDC.remove("to");
            MDC.remove("rate");
        }
    }

    private double getRandom(double min, double max) {
        return Math.round((min + Math.random() * (max - min)) * 10000.0) / 10000.0;
    }
}
