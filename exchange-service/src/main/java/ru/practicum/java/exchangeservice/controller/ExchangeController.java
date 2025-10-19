package ru.practicum.java.exchangeservice.controller;

import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.practicum.java.exchangeservice.dto.ExchangeRateResponseDto;
import ru.practicum.java.exchangeservice.model.ExchangeRate;
import ru.practicum.java.exchangeservice.service.ExchangeService;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Slf4j
public class ExchangeController {

    private final ExchangeService service;

    @Observed(
            name = "exchange.http.get-rates",
            contextualName = "get-rates",
            lowCardinalityKeyValues = {"app", "exchange-service"}
    )
    @GetMapping("/rates")
    public ResponseEntity<List<ExchangeRate>> getRates(@RequestParam(name = "base", defaultValue = "RUB") String base) {
        log.info("Получен запрос на все курсы от: {}", base);
        return ResponseEntity.ok(service.getRates(base));
    }

    @Observed(
            name = "exchange.http.get-rate",
            contextualName = "get-rate",
            lowCardinalityKeyValues = {"app", "exchange-service"}
    )
    @GetMapping("/rate")
    public ResponseEntity<ExchangeRateResponseDto> getRate(
            @RequestParam(name = "from") String from,
            @RequestParam(name = "to") String to
    ) {
        log.info("Получен запрос на курс: {} → {}", from, to);
        return service.getRate(from, to)
                .map(rate -> ResponseEntity.ok(new ExchangeRateResponseDto(rate)))
                .orElseGet(() -> {
                    log.warn("Курс не найден: {} → {}", from, to);
                    return ResponseEntity.notFound().build();
                });
    }

}
