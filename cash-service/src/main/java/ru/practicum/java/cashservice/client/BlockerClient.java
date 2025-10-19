package ru.practicum.java.cashservice.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import ru.practicum.java.cashservice.dto.BlockCheckRequestDto;
import ru.practicum.java.cashservice.dto.BlockCheckResponseDto;

@Component
@RequiredArgsConstructor
public class BlockerClient {

    @Value("${blocker-service.url}")
    private String blockerServiceUrl;

    private final RestTemplate restTemplate;

    private final MeterRegistry meterRegistry;

    @Observed(name = "cash.blocker.check", contextualName = "check-block",
            lowCardinalityKeyValues = {"component", "cash-service"})
    @Retry(name = "checkBlockRetry", fallbackMethod = "fallbackCheckBlock")
    @CircuitBreaker(name = "checkBlockCircuitBreaker", fallbackMethod = "fallbackCheckBlock")
    public boolean isBlocked(BlockCheckRequestDto checkRequest) {
        HttpEntity<BlockCheckRequestDto> entity = new HttpEntity<>(checkRequest);

        ResponseEntity<BlockCheckResponseDto> response = restTemplate.exchange(blockerServiceUrl, HttpMethod.POST, entity, BlockCheckResponseDto.class);

        return response.getBody() != null && response.getBody().isBlocked();
    }

    public boolean fallbackCheckBlock(BlockCheckRequestDto checkRequest, Throwable ex) {
        Counter.builder("cash_fallback_total")
                .tag("client", "blocker")
                .tag("method", "check")
                .register(meterRegistry)
                .increment();

        System.out.println("Fallback triggered for request: " + checkRequest + " " + ex.getMessage());
        return true;
    }

}
