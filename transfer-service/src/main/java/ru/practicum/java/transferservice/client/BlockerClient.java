package ru.practicum.java.transferservice.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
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
import ru.practicum.java.transferservice.dto.BlockCheckRequestDto;
import ru.practicum.java.transferservice.dto.BlockCheckResponseDto;

@Component
@RequiredArgsConstructor
@Slf4j
public class BlockerClient {

    @Value("${blocker-service.url}")
    private String blockerServiceUrl;

    private final RestTemplate restTemplate;

    @Observed(name = "blocker.check", contextualName = "check-block", lowCardinalityKeyValues = {"app", "transfer-service"})
    @Retry(name = "checkBlockRetry", fallbackMethod = "fallbackCheckBlock")
    @CircuitBreaker(name = "checkBlockCircuitBreaker", fallbackMethod = "fallbackCheckBlock")
    public boolean isBlocked(BlockCheckRequestDto checkRequest) {
        MDC.put("event", "blocker_check");
        try {
            HttpEntity<BlockCheckRequestDto> entity = new HttpEntity<>(checkRequest);

            ResponseEntity<BlockCheckResponseDto> response = restTemplate.exchange(blockerServiceUrl, HttpMethod.POST, entity, BlockCheckResponseDto.class);

            boolean blocked = response.getBody() != null && response.getBody().isBlocked();
            log.info("Blocker ответ: {}", blocked ? "BLOCKED" : "ALLOWED");
            return blocked;
        } finally {
            MDC.remove("event");
        }
    }

    public boolean fallbackCheckBlock(BlockCheckRequestDto checkRequest, Throwable ex) {
        log.error("Fallback blocker_check — {}", ex.getMessage());
        return true;
    }

}
