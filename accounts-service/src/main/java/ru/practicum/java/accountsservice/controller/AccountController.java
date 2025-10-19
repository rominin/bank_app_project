package ru.practicum.java.accountsservice.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.practicum.java.accountsservice.dto.UpdateBalanceRequest;
import ru.practicum.java.accountsservice.dto.UserAccountDto;
import ru.practicum.java.accountsservice.entity.Currency;
import ru.practicum.java.accountsservice.entity.UserAccount;
import ru.practicum.java.accountsservice.logging.LogContext;
import ru.practicum.java.accountsservice.repository.UserAccountRepository;
import ru.practicum.java.accountsservice.service.AccountService;

import javax.security.auth.login.AccountNotFoundException;
import java.util.List;

@RestController
@RequestMapping("/accounts")
@RequiredArgsConstructor
@Slf4j
public class AccountController {

    private final UserAccountRepository accountRepository;
    private final AccountService accountService;

    @GetMapping
    public ResponseEntity<List<UserAccount>> getAccounts(@RequestParam(name = "userId") Long userId) {
        try (LogContext logContext = LogContext.of(
                "event", "accounts_get",
                "user_id", String.valueOf(userId)
        )) {
            log.info("Получен запрос на список счетов");
            return ResponseEntity.ok(accountService.getAccounts(userId));
        }
    }

    @GetMapping("/byUsername/{username}")
    public ResponseEntity<List<UserAccount>> getAccounts(@PathVariable("username") String username) {
        return ResponseEntity.ok(accountService.getAccountsByUsername(username));
    }

    @PostMapping
    public ResponseEntity<Void> addAccount(@RequestParam(name = "userId") Long userId,
                                           @RequestParam(name = "currency") Currency currency) {
        try (LogContext logContext = LogContext.of(
                "event", "account_add",
                "user_id", String.valueOf(userId),
                "currency", currency.name()
        )) {
            log.info("Запрос на создание счёта");
            accountService.addAccount(userId, currency);
            MDC.put("result", "success");
            log.info("Счёт создан");
            return ResponseEntity.status(HttpStatus.CREATED).build();
        }
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(@RequestParam(name = "userId") Long userId,
                                              @RequestParam(name = "currency") Currency currency) {
        try (LogContext logContext = LogContext.of(
                "event", "account_delete",
                "user_id", String.valueOf(userId),
                "currency", currency.name()
        )) {
            log.info("Запрос на удаление счёта");
            accountService.deleteAccountByCurrency(userId, currency);
            MDC.put("result", "success");
            log.info("Счёт удалён");
            return ResponseEntity.noContent().build();
        }
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<UserAccountDto> getAccountById(@PathVariable("accountId") Long accountId) {
        return accountRepository.findById(accountId)
                .map(account -> UserAccountDto.builder()
                        .accountId(account.getId())
                        .userId(account.getUser().getId())
                        .username(account.getUser().getUsername())
                        .currency(account.getCurrency().name())
                        .balance(account.getBalance())
                        .build())
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{accountId}/balance")
    public ResponseEntity<Void> updateAccountBalance(@PathVariable("accountId") Long accountId, @RequestBody UpdateBalanceRequest request) throws AccountNotFoundException {
        try (LogContext logContext = LogContext.of(
                "event", "account_update_balance",
                "account_id", String.valueOf(accountId),
                "operation_type", request.getOperationType(),
                "amount", request.getAmount() == null ? null : request.getAmount().toPlainString()
        )) {
            log.info("Запрос на изменение баланса");
            accountService.updateBalance(accountId, request);
            MDC.put("result", "success");
            log.info("Баланс обновлён");
            return ResponseEntity.ok().build();
        } catch (IllegalArgumentException e) {
            MDC.put("result", "failed");
            log.warn("Не удалось изменить баланс: {}", e.getMessage());
            throw e;
        }
    }

    @PutMapping
    public ResponseEntity<Void> editAccount(@RequestParam(name = "userId") Long userId,
                                            @RequestParam(name = "accountId") Long accountId,
                                            @RequestParam(name = "currency") Currency currency) {
        accountService.editAccount(accountId, userId, currency);
        return ResponseEntity.ok().build();
    }

}
