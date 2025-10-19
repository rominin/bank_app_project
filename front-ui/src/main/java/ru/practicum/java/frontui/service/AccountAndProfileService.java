package ru.practicum.java.frontui.service;

import io.micrometer.observation.annotation.Observed;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.practicum.java.frontui.client.AccountClient;
import ru.practicum.java.frontui.dto.UserAccountDto;
import ru.practicum.java.frontui.dto.UserDto;
import ru.practicum.java.frontui.dto.UserUpdateDto;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AccountAndProfileService {

    private final AccountClient accountClient;

    @Observed(name = "ui.accounts.load-settings", contextualName = "load-account-settings",
            lowCardinalityKeyValues = {"component", "front-ui"})
    public Map<UserDto, List<UserAccountDto>> loadAccountSettings(HttpServletRequest request) {
        UserDto profile = accountClient.getUserInfo(request);
        List<UserAccountDto> accounts = accountClient.getAccounts(profile.getId());
        return Map.of(profile, accounts);
    }

    @Observed(name = "ui.profile.delete", contextualName = "delete-profile",
            lowCardinalityKeyValues = {"component", "front-ui"})
    public void deleteProfile(HttpServletRequest request) {
        accountClient.deleteProfile(request);
    }

    @Observed(name = "ui.profile.change-password", contextualName = "change-password",
            lowCardinalityKeyValues = {"component", "front-ui"})
    public void changePassword(String newPassword, HttpServletRequest request) {
        accountClient.changePassword(newPassword, request);
    }

    @Observed(name = "ui.profile.update", contextualName = "update-profile",
            lowCardinalityKeyValues = {"component", "front-ui"})
    public void updateProfile(UserUpdateDto updatedProfile, HttpServletRequest request) {
        accountClient.updateProfile(updatedProfile, request);
    }

    @Observed(name = "ui.accounts.delete", contextualName = "delete-account",
            lowCardinalityKeyValues = {"component", "front-ui"})
    public void deleteAccount(Long userId, String currency) {
        accountClient.deleteAccount(userId, currency);
    }

    @Observed(name = "ui.accounts.add", contextualName = "add-account",
            lowCardinalityKeyValues = {"component", "front-ui"})
    public void addAccount(Long userId, String currency) {
        accountClient.addAccount(userId, currency);
    }

    @Observed(name = "ui.accounts.edit", contextualName = "update-account-currency",
            lowCardinalityKeyValues = {"component", "front-ui"})
    public void updateAccountCurrency(Long accountId, Long userId, String currency) {
        accountClient.updateAccountCurrency(accountId, userId, currency);
    }

    @Observed(name = "ui.accounts.find-by-username", contextualName = "find-accounts-by-username",
            lowCardinalityKeyValues = {"component", "front-ui"})
    public List<UserAccountDto> findAccountsByUsername(String username) {
        return accountClient.findAccountsByUsername(username);
    }

}
