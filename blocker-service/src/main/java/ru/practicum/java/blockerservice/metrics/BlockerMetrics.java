package ru.practicum.java.blockerservice.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BlockerMetrics {

    private final MeterRegistry meterRegistry;

    public void decision(String decision, String operationType, String userId) {
        Counter.builder("blocker_decision_total")
                .description("Blocker decisions: blocked/allowed")
                .tag("decision", nz(decision))
                .tag("operation_type", nz(operationType))
                .tag("user_id", nz(userId))
                .register(meterRegistry)
                .increment();
    }

    public void amount(String decision, double amountRub) {
        DistributionSummary.builder("blocker_amount_rub")
                .description("Checked amounts (RUB)")
                .baseUnit("rub")
                .tag("decision", nz(decision))
                .publishPercentileHistogram()
                .register(meterRegistry)
                .record(amountRub);
    }

    private String nz(String v) {
        return v == null ? "unknown" : v;
    }

}
