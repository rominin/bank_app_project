package ru.practicum.java.exchangeservice.metrics;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

@Component
@RequiredArgsConstructor
public class RatesMetrics {

    private final AtomicLong lastRateEpochSeconds = new AtomicLong(Instant.now().getEpochSecond());
    private final MeterRegistry registry;

    @PostConstruct
    void init() {
        Gauge.builder("exchange_time_since_last_rate_seconds",
                        () -> Duration.between(
                                Instant.ofEpochSecond(lastRateEpochSeconds.get()),
                                Instant.now()
                        ).getSeconds()
                )
                .description("Seconds since last successful rate update")
                .strongReference(true)
                .register(registry);
    }

    public void markRateUpdated(Instant ts) {
        lastRateEpochSeconds.set(ts.getEpochSecond());
    }

}
