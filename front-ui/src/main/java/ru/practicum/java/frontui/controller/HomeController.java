package ru.practicum.java.frontui.controller;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ru.practicum.java.frontui.dto.*;
import ru.practicum.java.frontui.service.AccountAndProfileService;
import ru.practicum.java.frontui.service.CashService;
import ru.practicum.java.frontui.service.ExchangeService;
import ru.practicum.java.frontui.service.TransferService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/home")
@RequiredArgsConstructor
@Slf4j
public class HomeController {

    private final AccountAndProfileService accountAndProfileService;
    private final CashService cashService;
    private final TransferService transferService;
    private final ExchangeService exchangeService;
    private final MeterRegistry registry;

    @GetMapping
    public String home(@RequestParam(required = false, name = "recipientUsername") String recipientUsername,
                       @RequestParam(required = false, name = "fromAccountId") Long fromAccountId,
                       HttpServletRequest request, Model model) {
        MDC.put("event", "ui_home_open");
        MDC.put("page", "home");
        log.info("Открыт домашний экран");
        MDC.clear();

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated() || "anonymousUser".equals(authentication.getPrincipal())) {
            return "home-anonymous";
        }

        Map<UserDto, List<UserAccountDto>> userInfo = accountAndProfileService.loadAccountSettings(request);
        UserDto profile = userInfo.keySet().iterator().next();
        List<UserAccountDto> accounts = userInfo.get(profile);

        model.addAttribute("userId", profile.getId());
        model.addAttribute("username", profile.getUsername());
        model.addAttribute("firstName", profile.getFirstName());
        model.addAttribute("lastName", profile.getLastName());
        model.addAttribute("email", profile.getEmail());
        model.addAttribute("birthDate", profile.getDateOfBirth().toString());
        model.addAttribute("accounts", accounts);

        List<String> bases = List.of("RUB", "USD", "EUR", "CNY");

        Map<String, Map<String, BigDecimal>> exchangeTable = new LinkedHashMap<>();

        for (String base : bases) {
            List<ExchangeRateResponseDto> rates = exchangeService.getRates(base);
            Map<String, BigDecimal> row = rates.stream()
                    .collect(Collectors.toMap(ExchangeRateResponseDto::getTo, ExchangeRateResponseDto::getRate));
            exchangeTable.put(base, row);
        }

        model.addAttribute("exchangeTable", exchangeTable);

        if (recipientUsername != null && fromAccountId != null) {
            model.addAttribute("recipientUsername", recipientUsername);
            model.addAttribute("fromAccountId", fromAccountId);

            try {
                List<UserAccountDto> recipientAccounts = accountAndProfileService.findAccountsByUsername(recipientUsername);
                if (recipientAccounts.isEmpty()) {
                    model.addAttribute("recipientError", "У пользователя нет доступных счетов.");
                } else {
                    model.addAttribute("recipientAccounts", recipientAccounts);
                }
            } catch (Exception e) {
                model.addAttribute("recipientError", "Пользователь не найден.");
            }
        }

        return "home";
    }

    @PostMapping("/deleteProfile")
    public String deleteProfile(HttpServletRequest request, HttpServletResponse response, RedirectAttributes redirectAttributes) {
        MDC.put("event", "ui_profile_delete");
        MDC.put("action", "delete_profile");
        try {
            accountAndProfileService.deleteProfile(request);
            log.info("Профиль удалён");

            Cookie cookie = new Cookie("JWT", null);
            cookie.setHttpOnly(true);
            cookie.setMaxAge(0);
            cookie.setPath("/");
            response.addCookie(cookie);

            SecurityContextHolder.clearContext();

            return "redirect:/login?logout";
        } catch (HttpClientErrorException ex) {
            MDC.put("result", "failure");
            log.warn("Удаление профиля отклонено: {}", ex.getStatusCode());
            if (ex.getStatusCode() == HttpStatus.BAD_REQUEST) {
                redirectAttributes.addFlashAttribute("deleteError", "Невозможно удалить профиль: есть ненулевые счета.");
                return "redirect:/home";
            } else {
                throw ex;
            }
        } finally {
            MDC.clear();
        }
    }

    @PostMapping("/change-password")
    public String changePassword(@RequestParam(name = "newPassword") String newPassword, HttpServletRequest request, HttpServletResponse response, RedirectAttributes redirectAttributes) {
        MDC.put("event", "ui_profile_change_password");
        MDC.put("action", "change_password");

        if (newPassword == null || newPassword.isEmpty()) {
            redirectAttributes.addAttribute("passwordError", "Password cannot be empty.");
            return "redirect:/home";
        }

        try {
            accountAndProfileService.changePassword(newPassword, request);
            redirectAttributes.addAttribute("passwordSuccess", "Password has been changed.");
            log.info("Пароль изменён");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("passwordError", e.getMessage());
            MDC.put("result", "failure");
            log.warn("Ошибка смены пароля: {}", e.getMessage());
        } finally {
            MDC.clear();
        }

        return "redirect:/home";
    }

    @PostMapping("/updateProfile")
    public String updateProfile(@RequestParam("firstName") String firstName,
                                @RequestParam("lastName") String lastName,
                                @RequestParam("email") String email,
                                @RequestParam("birthDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate birthDate,
                                HttpServletRequest request,
                                RedirectAttributes redirectAttributes) {
        MDC.put("event", "ui_profile_update");
        MDC.put("action", "update_profile");

        if (ChronoUnit.YEARS.between(birthDate, LocalDate.now()) < 18) {
            redirectAttributes.addFlashAttribute("updateProfileError", "Возраст должен быть больше 18 лет.");
            return "redirect:/home";
        }

        try {
            accountAndProfileService.updateProfile(new UserUpdateDto("null", "null", firstName, lastName, email, birthDate), request);
            redirectAttributes.addFlashAttribute("updateProfileSuccess", true);
            log.info("Профиль обновлён");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("updateProfileError", "Ошибка при обновлении профиля.");
            MDC.put("result", "failure");
            log.warn("Ошибка обновления профиля");
        } finally {
            MDC.clear();
        }

        return "redirect:/home";
    }

    @PostMapping("/accounts/delete")
    public String deleteAccount(@RequestParam("userId") Long userId,
                                @RequestParam("currency") String currency,
                                RedirectAttributes redirectAttributes) {
        MDC.put("event", "ui_account_delete");
        MDC.put("action", "delete_account");
        MDC.put("user_id", String.valueOf(userId));
        MDC.put("currency", currency);
        try {
            accountAndProfileService.deleteAccount(userId, currency);
            log.info("Счёт удалён");
            return "redirect:/home";
        } catch (HttpClientErrorException ex) {
            MDC.put("result", "failure");
            log.warn("Ошибка удаления счёта: {}", ex.getMessage());

            if (ex.getStatusCode() == HttpStatus.BAD_REQUEST) {
                redirectAttributes.addFlashAttribute("deleteAccountError", "Не удалось удалить счёт: баланс ненулевой");
                return "redirect:/home";
            } else
                throw ex;
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("deleteAccountError", e.getMessage());
            return "redirect:/home";
        } finally {
            MDC.clear();
        }
    }

    @PostMapping("/accounts/add")
    public String addAccount(@RequestParam("userId") Long userId,
                             @RequestParam("currency") String currency,
                             RedirectAttributes redirectAttributes) {
        MDC.put("event", "ui_account_add");
        MDC.put("action", "add_account");
        MDC.put("user_id", String.valueOf(userId));
        MDC.put("currency", currency);
        try {
            accountAndProfileService.addAccount(userId, currency);
            log.info("Счёт добавлен");
            return "redirect:/home";
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.BAD_REQUEST) {
                redirectAttributes.addFlashAttribute("addAccountError", "Error by account creation: account in this currency already exists.");
                return "redirect:/home";
            } else
                throw ex;
        } catch (Exception e) {
            MDC.put("result", "failure");
            log.warn("Ошибка добавления счёта: {}", e.getMessage());
            redirectAttributes.addFlashAttribute("addAccountError", e.getMessage());
            return "redirect:/home";
        } finally {
            MDC.clear();
        }
    }

    @PostMapping("/accounts/edit")
    public String editAccount(@RequestParam("userId") Long userId,
                              @RequestParam("accountId") Long accountId,
                              @RequestParam("currency") String currency,
                              RedirectAttributes redirectAttributes) {
        MDC.put("event", "ui_account_edit");
        MDC.put("action", "edit_account");
        MDC.put("user_id", String.valueOf(userId));
        MDC.put("account_id", String.valueOf(accountId));
        MDC.put("currency", currency);
        try {
            accountAndProfileService.updateAccountCurrency(accountId, userId, currency);
            log.info("Счёт обновлён");
            return "redirect:/home";
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.BAD_REQUEST) {
                redirectAttributes.addFlashAttribute("editAccountError", "Error by account editing: account in this currency already exists.");
                return "redirect:/home";
            } else
                throw ex;
        } catch (Exception e) {
            MDC.put("result", "failure");
            log.warn("Ошибка изменения счёта: {}", e.getMessage());
            redirectAttributes.addFlashAttribute("editAccountError", e.getMessage());
            return "redirect:/home";
        } finally {
            MDC.clear();
        }
    }

    @PostMapping("/cash")
    public String processCashOperation(
            @RequestParam("accountId") Long accountId,
            @RequestParam("amount") BigDecimal amount,
            @RequestParam("operationType") String operationType,
            RedirectAttributes redirectAttributes
    ) {
        MDC.put("event", "ui_cash");
        MDC.put("action", "cash_operation");
        MDC.put("account_id", String.valueOf(accountId));
        MDC.put("operation_type", operationType);
        try {
            OperationRequestDto dto = OperationRequestDto.builder()
                    .accountId(accountId)
                    .amount(amount)
                    .operationType(operationType)
                    .build();

            log.info("Кэш-операция отправлена");
            cashService.processOperation(dto);

            redirectAttributes.addFlashAttribute("cashSuccess", operationType.equals("DEPOSIT")
                    ? "Средства успешно внесены"
                    : "Средства успешно сняты");
        } catch (HttpClientErrorException e) {
            MDC.put("result", "failure");
            log.warn("Кэш-операция отклонена: {}", e.getStatusCode());
            redirectAttributes.addFlashAttribute("cashError", e.getStatusCode() == HttpStatus.BAD_REQUEST
                    ? "Недостаточно средств для снятия" : "Ошибка при выполнении операции");
        } finally {
            MDC.clear();
        }

        return "redirect:/home";
    }

    @PostMapping("/transfer")
    public String selfTransfer(@ModelAttribute TransferRequestDto request,
                               RedirectAttributes redirectAttributes) {
        String fromUser = currentUsername();
        MDC.put("event", "ui_transfer");
        MDC.put("action", "transfer_self");
        MDC.put("from_account_id", String.valueOf(request.getFromAccountId()));
        MDC.put("to_account_id", String.valueOf(request.getToAccountId()));
        try {
            transferService.transfer(request);
            redirectAttributes.addFlashAttribute("selfTransferSuccess", "Перевод выполнен успешно!");
            log.info("Перевод (self) отправлен");
        } catch (HttpClientErrorException.BadRequest e) {
            redirectAttributes.addFlashAttribute("selfTransferError", "Ошибка: " + e.getResponseBodyAsString());
            registry.counter("ui_transfer_failed_total",
                    "kind", "self",
                    "fromUser", fromUser != null ? fromUser : "anonymous",
                    "fromAccountId", String.valueOf(request.getFromAccountId()),
                    "toAccountId", String.valueOf(request.getToAccountId())
            ).increment();
        } catch (Exception e) {
            MDC.put("result", "failure");
            log.warn("Перевод (self) отклонён: {}", e.getMessage());
            registry.counter("ui_transfer_failed_total",
                    "kind", "self",
                    "fromUser", fromUser != null ? fromUser : "anonymous",
                    "fromAccountId", String.valueOf(request.getFromAccountId()),
                    "toAccountId", String.valueOf(request.getToAccountId())
            ).increment();
            redirectAttributes.addFlashAttribute("selfTransferError", "Непредвиденная ошибка: " + e.getMessage());
        } finally {
            MDC.clear();
        }
        return "redirect:/home";
    }

    @PostMapping("/transferToUser")
    public String transferToUser(@RequestParam("fromAccountId") Long fromAccountId,
                                 @RequestParam("toAccountId") Long toAccountId,
                                 @RequestParam("amount") BigDecimal amount,
                                 RedirectAttributes redirectAttributes) {
        String fromUser = currentUsername();
        MDC.put("event", "ui_transfer");
        MDC.put("action", "transfer_to_user");
        MDC.put("from_account_id", String.valueOf(fromAccountId));
        MDC.put("to_account_id", String.valueOf(toAccountId));
        try {
            transferService.transfer(new TransferRequestDto(fromAccountId, toAccountId, amount));
            redirectAttributes.addFlashAttribute("transferToUserSuccess", "Перевод успешно выполнен!");
            log.info("Перевод (to user) отправлен");
        } catch (HttpClientErrorException.BadRequest e) {
            registry.counter("ui_transfer_failed_total",
                    "kind", "toUser",
                    "fromUser", fromUser != null ? fromUser : "anonymous",
                    "fromAccountId", String.valueOf(fromAccountId),
                    "toAccountId", String.valueOf(toAccountId)
            ).increment();
            redirectAttributes.addFlashAttribute("transferToUserError", "Ошибка: " + e.getResponseBodyAsString());
        } catch (Exception e) {
            MDC.put("result", "failure");
            log.warn("Перевод (to user) отклонён: {}", e.getMessage());
            registry.counter("ui_transfer_failed_total",
                    "kind", "toUser",
                    "fromUser", fromUser != null ? fromUser : "anonymous",
                    "fromAccountId", String.valueOf(fromAccountId),
                    "toAccountId", String.valueOf(toAccountId)
            ).increment();
            redirectAttributes.addFlashAttribute("transferToUserError", "Непредвиденная ошибка: " + e.getMessage());
        } finally {
            MDC.clear();
        }
        return "redirect:/home";
    }

    private String currentUsername() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return (a != null && a.isAuthenticated() && a.getPrincipal() != null) ? a.getName() : null;
    }

}
