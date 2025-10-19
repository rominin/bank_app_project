package ru.practicum.java.transferservice.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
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
@Slf4j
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

        MDC.put("event", "transfer_started");
        MDC.put("from_account_id", String.valueOf(from.getAccountId()));
        MDC.put("to_account_id", String.valueOf(to.getAccountId()));
        MDC.put("from_user", fromUser);
        MDC.put("to_user", toUser);
        MDC.put("scope", scope);
        MDC.put("amount", request.getAmount().toPlainString());
        MDC.put("currency_from", from.getCurrency().name());
        MDC.put("currency_to", to.getCurrency().name());

        registry.counter("transfer_attempts_total",
                "scope", scope, "from_user", fromUser, "to_user", toUser).increment();

        try {
            log.info("Запуск перевода: {} {} -> {}, account {} -> {}",
                    request.getAmount(), from.getCurrency(), to.getCurrency(),
                    from.getAccountId(), to.getAccountId());

            boolean blocked = blockerClient.isBlocked(BlockCheckRequestDto.builder()
                    .userId(fromUser)
                    .operationType("WITHDRAW")
                    .amount(request.getAmount())
                    .build());

            if (blocked) {
                MDC.put("event", "transfer_blocked");
                MDC.put("result", "blocked");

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
                log.warn("Перевод заблокирован блокером");
                throw new RuntimeException("Operation blocked due to suspicious amount");
            }

            if (request.getAmount().compareTo(from.getBalance()) > 0) {
                MDC.put("event", "transfer_insufficient");
                MDC.put("result", "insufficient");

                registry.counter("transfer_failed_total",
                                "reason", "insufficient_funds",
                                "scope", scope, "from_user", fromUser, "to_user", toUser,
                                "from_acc", String.valueOf(from.getAccountId()),
                                "to_acc", String.valueOf(to.getAccountId()))
                        .increment();
                log.warn("Недостаточно средств для списания");
                throw new IllegalArgumentException("Insufficient funds");
            }

            BigDecimal amountToWithdraw = request.getAmount();
            BigDecimal amountToDeposit;

            if (from.getCurrency().equals(to.getCurrency())) {
                amountToDeposit = amountToWithdraw;
            } else {
                try {
                    MDC.put("event", "transfer_rate_fetch");
                    BigDecimal rate = exchangeClient.getExchangeRate(from.getCurrency(), to.getCurrency());
                    amountToDeposit = amountToWithdraw.multiply(rate);
                    log.info("Получен курс {}->{}: {}, к зачислению: {}",
                            from.getCurrency(), to.getCurrency(), rate, amountToDeposit);
                } catch (Exception ex) {
                    MDC.put("event", "transfer_exchange_unavailable");
                    MDC.put("result", "exchange_unavailable");

                    registry.counter("transfer_failed_total",
                                    "reason", "exchange_unavailable",
                                    "scope", scope, "from_user", fromUser, "to_user", toUser,
                                    "from_acc", String.valueOf(from.getAccountId()),
                                    "to_acc", String.valueOf(to.getAccountId()))
                            .increment();
                    log.error("Не удалось получить курс конвертации", ex);
                    throw ex;
                }
            }

            try {
                MDC.put("event", "transfer_update_balances");
                accountClient.updateBalance(from.getAccountId(), UpdateBalanceRequestDto.builder()
                        .amount(amountToWithdraw)
                        .operationType("WITHDRAW")
                        .build());

                accountClient.updateBalance(to.getAccountId(), UpdateBalanceRequestDto.builder()
                        .amount(amountToDeposit)
                        .operationType("DEPOSIT")
                        .build());
            } catch (Exception ex) {
                MDC.put("event", "transfer_update_failed");
                MDC.put("result", "update_failed");

                registry.counter("transfer_failed_total",
                                "reason", "update_failed",
                                "scope", scope, "from_user", fromUser, "to_user", toUser,
                                "from_acc", String.valueOf(from.getAccountId()),
                                "to_acc", String.valueOf(to.getAccountId()))
                        .increment();
                log.error("Ошибка обновления балансов", ex);
                throw ex;
            }

            MDC.put("event", "transfer_success");
            MDC.put("result", "success");
            Timer.builder("transfer_duration_seconds")
                    .description("End-to-end transfer duration")
                    .tags("scope", scope, "status", "success")
                    .register(registry)
                    .record(Duration.between(start, Instant.now()));
            log.info("Перевод завершён успешно");

            notificationProducer.send(NotificationRequestDto.builder()
                    .userId(from.getUserId().toString())
                    .userName(from.getUsername())
                    .message(String.format("%s %.2f %s",
                            "WITHDRAW", request.getAmount(),
                            from.getCurrency()))
                    .build());
        } catch (RuntimeException ex) {
            // время неуспешного перевода
            Timer.builder("transfer_duration_seconds")
                    .description("End-to-end transfer duration")
                    .tags("scope", scope, "status", "failed")
                    .register(registry)
                    .record(Duration.between(start, Instant.now()));
            throw ex;
        } finally {
            MDC.clear();
        }
    }

}
