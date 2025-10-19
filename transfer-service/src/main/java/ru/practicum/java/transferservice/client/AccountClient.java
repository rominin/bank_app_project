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
import ru.practicum.java.transferservice.dto.UpdateBalanceRequestDto;
import ru.practicum.java.transferservice.dto.UserAccountDto;

@Component
@RequiredArgsConstructor
@Slf4j
public class AccountClient {

    @Value("${account-service.url}")
    private String accountServiceUrl;

    private final RestTemplate restTemplate;

    @Observed(name = "accounts.get", contextualName = "get-account", lowCardinalityKeyValues = {"app", "transfer-service"})
    @Retry(name = "accountRetry", fallbackMethod = "fallbackGetAccount")
    @CircuitBreaker(name = "accountCircuitBreaker", fallbackMethod = "fallbackGetAccount")
    public UserAccountDto getAccount(Long accountId) {
        MDC.put("event", "account_get");
        MDC.put("account_id", String.valueOf(accountId));
        try {
            ResponseEntity<UserAccountDto> profileResponse = restTemplate.exchange(
                    accountServiceUrl + "/" + accountId,
                    HttpMethod.GET,
                    null,
                    UserAccountDto.class
            );

            UserAccountDto user = profileResponse.getBody();
            if (user == null) {
                throw new IllegalStateException("User profile could not be loaded");
            }

            log.info("Получен аккаунт {}", accountId);

            return user;
        } finally {
            MDC.remove("event");
            MDC.remove("account_id");
        }
    }

    public UserAccountDto fallbackGetAccount(Long accountId, Throwable ex) {
        log.error("Fallback account_get {} — {}", accountId, ex.getMessage());
        return null;
    }

    @Observed(name = "accounts.update", contextualName = "update-balance", lowCardinalityKeyValues = {"app", "transfer-service"})
    @Retry(name = "updateRetry", fallbackMethod = "fallbackUpdate")
    @CircuitBreaker(name = "updateCircuitBreaker", fallbackMethod = "fallbackUpdate")
    public void updateBalance(Long accountId, UpdateBalanceRequestDto requestDto) {
        MDC.put("event", "account_update");
        MDC.put("account_id", String.valueOf(accountId));
        try {
            restTemplate.exchange(
                    accountServiceUrl + "/" + accountId + "/balance",
                    HttpMethod.PUT,
                    new HttpEntity<>(requestDto),
                    Void.class
            );
            log.info("Баланс обновлён {}", accountId);
        } finally {
            MDC.remove("event");
            MDC.remove("account_id");
        }
    }

    public void fallbackUpdate(Long accountId, UpdateBalanceRequestDto requestDto, Throwable ex) {
        log.error("Fallback account_update {} — {}", accountId, ex.getMessage());
        throw new RuntimeException("Balance update failed", ex);
    }
}
