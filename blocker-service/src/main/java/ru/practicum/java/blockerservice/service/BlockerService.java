package ru.practicum.java.blockerservice.service;

import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import ru.practicum.java.blockerservice.dto.BlockCheckRequest;
import ru.practicum.java.blockerservice.dto.BlockCheckResponse;
import ru.practicum.java.blockerservice.metrics.BlockerMetrics;

import java.math.BigDecimal;
import java.util.Locale;

@Service
@Slf4j
@RequiredArgsConstructor
public class BlockerService {

    private static final BigDecimal BLOCK_THRESHOLD = BigDecimal.valueOf(100_000);
    private final BlockerMetrics blockerMetrics;

    @Observed(
            name = "blocker.check",
            contextualName = "blocker-check",
            lowCardinalityKeyValues = {"component", "blocker-service"}
    )
    public BlockCheckResponse check(BlockCheckRequest request) {
        try {
            MDC.put("event", "blocker_evaluate");
            MDC.put("operation_type", request.getOperationType());
            MDC.put("user_id", request.getUserId());
            MDC.put("amount", String.valueOf(request.getAmount()));

            log.debug("Threshold={}, amount={}", BLOCK_THRESHOLD, request.getAmount());

            boolean blocked = request.getAmount().compareTo(BLOCK_THRESHOLD) > 0;

            String decision = blocked ? "blocked" : "allowed";

            blockerMetrics.decision(decision, request.getOperationType(), request.getUserId());
            blockerMetrics.amount(decision, request.getAmount().doubleValue());

            MDC.put("decision", decision);

            if (blocked) {
                String reason = String.format(Locale.US, "Operation blocked: %.2f > %.2f RUB", request.getAmount(), BLOCK_THRESHOLD);
                MDC.put("event", "block_decision_made");
                log.warn("BLOCKED {} for user {} - {}", request.getOperationType(), request.getUserId(), reason);
                return new BlockCheckResponse(true, reason);
            }

            MDC.put("event", "block_decision_made");
            log.info("ALLOWED {} for user {} - OK", request.getOperationType(), request.getUserId());
            return new BlockCheckResponse(false, "Operation allowed.");
        } catch (Exception e) {
            MDC.put("event", "block_check_error");
            log.error("Ошибка при проверке операции user={}, op={}",
                    request.getUserId(), request.getOperationType(), e);
            throw e;
        } finally {
            MDC.clear();
        }
    }

}
