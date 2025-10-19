package ru.practicum.java.blockerservice.controller;

import io.micrometer.core.annotation.Timed;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.practicum.java.blockerservice.dto.BlockCheckRequest;
import ru.practicum.java.blockerservice.dto.BlockCheckResponse;
import ru.practicum.java.blockerservice.service.BlockerService;

@RestController
@RequiredArgsConstructor
@Slf4j
public class BlockerController {

    private final BlockerService blockerService;

    @Timed(value = "http_blocker_check", histogram = true)
    @PostMapping("/check")
    public ResponseEntity<BlockCheckResponse> check(@Valid @RequestBody BlockCheckRequest request) {
        try {
            MDC.put("event", "block_check_received");
            MDC.put("operation_type", request.getOperationType());
            MDC.put("user_id", request.getUserId());
            MDC.put("amount", String.valueOf(request.getAmount()));

            log.info("Поступил запрос на проверку, user={}, op={}, amount={}",
                    request.getUserId(), request.getOperationType(), request.getAmount());

            log.debug("Полный payload: {}", request);

            BlockCheckResponse resp = blockerService.check(request);

            MDC.put("event", "block_check_completed");
            MDC.put("decision", resp.isBlocked() ? "blocked" : "allowed");
            log.info("Решение: {}", resp.isBlocked() ? "BLOCKED" : "ALLOWED");

            return ResponseEntity.ok(resp);
        } finally {
            MDC.clear();
        }
    }

}
