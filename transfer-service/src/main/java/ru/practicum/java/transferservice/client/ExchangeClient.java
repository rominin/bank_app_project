package ru.practicum.java.transferservice.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import ru.practicum.java.transferservice.dto.ExchangeRateResponseDto;
import ru.practicum.java.transferservice.entity.Currency;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExchangeClient {

    @Value("${exchange-service.url}")
    private String exchangeServiceUrl;

    private final RestTemplate restTemplate;

    @Observed(name = "exchange.get-rate", contextualName = "get-exchange-rate", lowCardinalityKeyValues = {"app", "transfer-service"})
    @Retry(name = "exchangeRetry", fallbackMethod = "fallbackExchange")
    @CircuitBreaker(name = "exchangeCircuitBreaker", fallbackMethod = "fallbackExchange")
    public BigDecimal getExchangeRate(Currency from, Currency to) {
        MDC.put("event", "exchange_rate_get");
        MDC.put("from", from.name());
        MDC.put("to", to.name());
        try {
            String url = String.format("%s/rate?from=%s&to=%s", exchangeServiceUrl, from, to);

            ResponseEntity<ExchangeRateResponseDto> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    null,
                    ExchangeRateResponseDto.class
            );

            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("Exchange rate unavailable");
            }
            log.info("Курс получен");
            return response.getBody().getRate();
        } finally {
            MDC.remove("event");
            MDC.remove("from");
            MDC.remove("to");
        }
    }

    public BigDecimal fallbackExchange(Currency from, Currency to, Throwable ex) {
        log.error("Fallback exchange_rate_get {}->{} — {}", from, to, ex.getMessage());
        return BigDecimal.ZERO;
    }

}
