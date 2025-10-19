package ru.practicum.java.accountsservice.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LoginMetrics {

    private final MeterRegistry meterRegistry;

    public void incLoginSuccess(String userName) {
        Counter.builder("auth_login_success_total")
                .description("Successful logins")
                .tag("username", userName)
                .register(meterRegistry)
                .increment();
    }

    public void incLoginFailure(String userName, String reason) {
        Counter.builder("auth_login_failure_total")
                .description("Failed logins")
                .tag("username", userName)
                .tag("reason", reason)
                .register(meterRegistry)
                .increment();
    }

}
