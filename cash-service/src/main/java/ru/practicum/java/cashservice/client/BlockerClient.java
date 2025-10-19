package ru.practicum.java.cashservice.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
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
@Slf4j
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
        MDC.put("event", "block_check_attempt");
        MDC.put("operation_type", checkRequest.getOperationType());
        MDC.put("user_id", checkRequest.getUserId());
        MDC.put("amount", checkRequest.getAmount().toPlainString());
        try {
            HttpEntity<BlockCheckRequestDto> entity = new HttpEntity<>(checkRequest);


            ResponseEntity<BlockCheckResponseDto> response = restTemplate.exchange(blockerServiceUrl, HttpMethod.POST, entity, BlockCheckResponseDto.class);

            boolean blocked = response.getBody() != null && response.getBody().isBlocked();
            MDC.put("event", blocked ? "block_check_blocked" : "block_check_allowed");
            log.info("Проверка блокировок: {}", blocked ? "BLOCKED" : "ALLOWED");
            return blocked;
        } catch (Exception e) {
            MDC.put("event", "block_check_error");
            log.error("Ошибка при проверке в blocker-service", e);
            throw e;
        } finally {
            MDC.remove("event");
        }
    }

    public boolean fallbackCheckBlock(BlockCheckRequestDto checkRequest, Throwable ex) {
        Counter.builder("cash_fallback_total")
                .tag("client", "blocker")
                .tag("method", "check")
                .register(meterRegistry)
                .increment();

        log.error("Fallback triggered for request: " + checkRequest + " " + ex.getMessage());
        return true;
    }

}
