package ru.practicum.java.cashservice.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import ru.practicum.java.cashservice.client.AccountClient;
import ru.practicum.java.cashservice.client.BlockerClient;
import ru.practicum.java.cashservice.dto.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class CashService {

    private final AccountClient accountClient;
    private final BlockerClient blockerClient;
    private final NotificationProducer notificationProducer;
    private final MeterRegistry meterRegistry;

    private Counter opCounter(String result, String operationType) {
        return Counter.builder("cash_operation_total")
                .tag("result", result)
                .tag("operation_type", operationType)
                .register(meterRegistry);
    }

    @Observed(
            name = "cash.process",
            contextualName = "cash-process",
            lowCardinalityKeyValues = {"component", "cash-service"}
    )
    public void process(OperationRequestDto dto) {
        MDC.put("event", "cash_request_received");
        MDC.put("operation_type", dto.getOperationType());
        MDC.put("account_id", String.valueOf(dto.getAccountId()));
        MDC.put("amount", dto.getAmount().toPlainString());

        try {
            UserAccountDto account = accountClient.getAccount(dto.getAccountId());
            if (account != null) {
                MDC.put("user_id", String.valueOf(account.getUserId()));
                MDC.put("username", account.getUsername() == null ? "unknown" : account.getUsername());
                MDC.put("currency", account.getCurrency());
            }

            boolean blocked = blockerClient.isBlocked(BlockCheckRequestDto.builder()
                    .userId(account.getUserId().toString())
                    .operationType(dto.getOperationType())
                    .amount(dto.getAmount())
                    .build());

            if (blocked) {
                MDC.put("event", "cash_blocked");
                MDC.put("result", "blocked");
                log.warn("Операция отклонена блокером");
                opCounter("blocked", dto.getOperationType()).increment();
                throw new RuntimeException("Operation blocked due to suspicious amount");
            }

            if ("WITHDRAW".equalsIgnoreCase(dto.getOperationType())
                    && dto.getAmount().compareTo(account.getBalance()) > 0) {
                MDC.put("event", "cash_insufficient");
                MDC.put("result", "insufficient");
                log.warn("Недостаточно средств: запрошено {} при балансе {}", dto.getAmount(), account.getBalance());
                opCounter("insufficient", dto.getOperationType()).increment();
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Withdraw amount exceeds balance");
            }

            try {
                accountClient.updateBalance(account.getAccountId(), UpdateBalanceRequestDto.builder()
                        .amount(dto.getAmount())
                        .operationType(dto.getOperationType())
                        .build());

                notificationProducer.send(
                        NotificationRequestDto.builder()
                                .userId(account.getUserId().toString())
                                .userName(account.getUsername())
                                .message(String.format("%s %.2f %s",
                                        dto.getOperationType(), dto.getAmount(), account.getCurrency()))
                                .build()
                );

                MDC.put("event", "cash_success");
                MDC.put("result", "success");
                log.info("Операция успешно выполнена");
                opCounter("success", dto.getOperationType()).increment();
            } catch (Exception e) {
                MDC.put("event", "cash_error");
                MDC.put("result", "error");
                log.error("Ошибка при выполнении операции", e);
                opCounter("error", dto.getOperationType()).increment();
                throw e;
            }
        } finally {
            MDC.clear();
        }

    }

}
