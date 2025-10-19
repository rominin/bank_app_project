package ru.practicum.java.transferservice.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.practicum.java.transferservice.client.AccountClient;
import ru.practicum.java.transferservice.client.BlockerClient;
import ru.practicum.java.transferservice.client.ExchangeClient;
import ru.practicum.java.transferservice.dto.*;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class TransferService {

    private final AccountClient accountClient;
    private final BlockerClient blockerClient;
    private final ExchangeClient exchangeClient;
    private final NotificationProducer notificationProducer;
    private final MeterRegistry registry;

    @Observed(
            name = "transfer.process",
            contextualName = "transfer-process",
            lowCardinalityKeyValues = {"app", "transfer-service"}
    )
    public void transfer(TransferRequestDto request) {
        Instant start = Instant.now();

        UserAccountDto from = accountClient.getAccount(request.getFromAccountId());
        UserAccountDto to = accountClient.getAccount(request.getToAccountId());

        String scope = from.getUserId().equals(to.getUserId()) ? "self" : "to_other";
        String fromUser = String.valueOf(from.getUserId());
        String toUser = String.valueOf(to.getUserId());

        registry.counter("transfer_attempts_total",
                "scope", scope, "from_user", fromUser, "to_user", toUser).increment();

        try {
            boolean blocked = blockerClient.isBlocked(BlockCheckRequestDto.builder()
                    .userId(fromUser)
                    .operationType("WITHDRAW")
                    .amount(request.getAmount())
                    .build());

            if (blocked) {
                registry.counter("transfer_blocked_total",
                                "scope", scope, "from_user", fromUser, "to_user", toUser,
                                "from_acc", String.valueOf(from.getAccountId()),
                                "to_acc", String.valueOf(to.getAccountId()))
                        .increment();

                registry.counter("transfer_failed_total",
                                "reason", "blocked",
                                "scope", scope, "from_user", fromUser, "to_user", toUser,
                                "from_acc", String.valueOf(from.getAccountId()),
                                "to_acc", String.valueOf(to.getAccountId()))
                        .increment();
                throw new RuntimeException("Operation blocked due to suspicious amount");
            }

            if (request.getAmount().compareTo(from.getBalance()) > 0) {
                registry.counter("transfer_failed_total",
                                "reason", "insufficient_funds",
                                "scope", scope, "from_user", fromUser, "to_user", toUser,
                                "from_acc", String.valueOf(from.getAccountId()),
                                "to_acc", String.valueOf(to.getAccountId()))
                        .increment();
                throw new IllegalArgumentException("Insufficient funds");
            }

            BigDecimal amountToWithdraw = request.getAmount();
            BigDecimal amountToDeposit;

            if (from.getCurrency().equals(to.getCurrency())) {
                amountToDeposit = amountToWithdraw;
            } else {
                try {
                    BigDecimal rate = exchangeClient.getExchangeRate(from.getCurrency(), to.getCurrency());
                    amountToDeposit = amountToWithdraw.multiply(rate);
                } catch (Exception ex) {
                    registry.counter("transfer_failed_total",
                                    "reason", "exchange_unavailable",
                                    "scope", scope, "from_user", fromUser, "to_user", toUser,
                                    "from_acc", String.valueOf(from.getAccountId()),
                                    "to_acc", String.valueOf(to.getAccountId()))
                            .increment();
                    throw ex;
                }
            }

            try {
                accountClient.updateBalance(from.getAccountId(), UpdateBalanceRequestDto.builder()
                        .amount(amountToWithdraw)
                        .operationType("WITHDRAW")
                        .build());

                accountClient.updateBalance(to.getAccountId(), UpdateBalanceRequestDto.builder()
                        .amount(amountToDeposit)
                        .operationType("DEPOSIT")
                        .build());
            } catch (Exception ex) {
                registry.counter("transfer_failed_total",
                                "reason", "update_failed",
                                "scope", scope, "from_user", fromUser, "to_user", toUser,
                                "from_acc", String.valueOf(from.getAccountId()),
                                "to_acc", String.valueOf(to.getAccountId()))
                        .increment();
                throw ex;
            }

            Timer.builder("transfer_duration_seconds")
                    .description("End-to-end transfer duration")
                    .tags("scope", scope, "status", "success")
                    .register(registry)
                    .record(Duration.between(start, Instant.now()));

            notificationProducer.send(NotificationRequestDto.builder()
                    .userId(from.getUserId().toString())
                    .userName(from.getUsername())
                    .message(String.format("%s %.2f %s",
                            "WITHDRAW", request.getAmount(),
                            from.getCurrency()))
                    .build());
        } catch (RuntimeException ex) {
            Timer.builder("transfer_duration_seconds")
                    .description("End-to-end transfer duration")
                    .tags("scope", scope, "status", "failed")
                    .register(registry)
                    .record(Duration.between(start, Instant.now()));
            throw ex;
        }
    }

}
