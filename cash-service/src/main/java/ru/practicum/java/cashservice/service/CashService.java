package ru.practicum.java.cashservice.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import ru.practicum.java.cashservice.client.AccountClient;
import ru.practicum.java.cashservice.client.BlockerClient;
import ru.practicum.java.cashservice.dto.*;

@Service
@RequiredArgsConstructor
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
        UserAccountDto account = accountClient.getAccount(dto.getAccountId());

        boolean blocked = blockerClient.isBlocked(BlockCheckRequestDto.builder()
                .userId(account.getUserId().toString())
                .operationType(dto.getOperationType())
                .amount(dto.getAmount())
                .build());

        if (blocked) {
            opCounter("blocked", dto.getOperationType()).increment();
            throw new RuntimeException("Operation blocked due to suspicious amount");
        }

        if ("WITHDRAW".equalsIgnoreCase(dto.getOperationType())
                && dto.getAmount().compareTo(account.getBalance()) > 0) {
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

            opCounter("success", dto.getOperationType()).increment();
        } catch (Exception e) {
            opCounter("error", dto.getOperationType()).increment();
            throw e;
        }

    }

}
