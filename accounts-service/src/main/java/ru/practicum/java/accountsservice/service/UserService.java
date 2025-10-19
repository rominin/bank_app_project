package ru.practicum.java.accountsservice.service;

import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import ru.practicum.java.accountsservice.dto.LoginRequestDto;
import ru.practicum.java.accountsservice.dto.UserRegistrationDto;
import ru.practicum.java.accountsservice.entity.User;
import ru.practicum.java.accountsservice.logging.LogContext;
import ru.practicum.java.accountsservice.metrics.LoginMetrics;
import ru.practicum.java.accountsservice.repository.UserRepository;
import ru.practicum.java.accountsservice.security.JwtUtil;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final LoginMetrics loginMetrics;

    @Observed(name = "auth.register", contextualName = "register-user",
            lowCardinalityKeyValues = {"component", "accounts-service"})
    public void registerUser(UserRegistrationDto dto) {
        if (userRepository.existsByUsername(dto.getUsername())) {
            throw new IllegalArgumentException("Username already taken");
        }

        if (userRepository.existsByEmail(dto.getEmail())) {
            throw new IllegalArgumentException("Email already in use");
        }

        if (Period.between(dto.getBirthDate(), LocalDate.now()).getYears() < 18) {
            throw new IllegalArgumentException("User must be at least 18 years old");
        }

        User user = User.builder()
                .username(dto.getUsername())
                .password(passwordEncoder.encode(dto.getPassword()))
                .firstName(dto.getFirstName())
                .lastName(dto.getLastName())
                .email(dto.getEmail())
                .dateOfBirth(dto.getBirthDate())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        userRepository.save(user);
    }

    @Observed(name = "auth.login", contextualName = "authenticate",
            lowCardinalityKeyValues = {"component", "accounts-service"})
    public String authenticateUser(LoginRequestDto dto) {
        String userName = dto.getUsername();

        try (LogContext logContext = LogContext.of(
                "event", "auth_login",
                "username", userName
        )) {
            log.info("Попытка логина");
            User user;
            try {
                user = getByUsername(userName);
            } catch (UsernameNotFoundException e) {
                MDC.put("result", "failed");
                MDC.put("reason", "user_not_found");
                log.warn("Логин отклонён: пользователь не найден");
                loginMetrics.incLoginFailure(userName, "user_not_found");
                throw e;
            }

            if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
                MDC.put("result", "failed");
                MDC.put("reason", "bad_credentials");
                log.warn("Логин отклонён: неверные учётные данные");
                loginMetrics.incLoginFailure(userName, "bad_credentials");
                throw new BadCredentialsException("Invalid password");
            }

            String token = jwtUtil.generateToken(user.getUsername());
            MDC.put("result", "success");
            log.info("Логин успешен");
            loginMetrics.incLoginSuccess(userName);
            return token;
        }
    }

    @Observed(name = "auth.get-by-username", contextualName = "load-user",
            lowCardinalityKeyValues = {"component", "accounts-service"})
    public User getByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }

}
