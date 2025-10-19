package ru.practicum.java.exchangeservice.exceptions;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(Exception.class)
    public ResponseEntity<?> onAny(Exception e) {
        log.error("Необработанная ошибка REST", e);
        return ResponseEntity.internalServerError().build();
    }
}
