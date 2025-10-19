package ru.practicum.java.accountsservice.logging;

import org.slf4j.MDC;

import java.util.Map;

public class LogContext implements AutoCloseable {

    public static LogContext of(Map<String, String> map) {
        map.forEach((k, v) -> {
            if (v != null) {
                MDC.put(k, v);
            }
        });
        return new LogContext();
    }

    public static LogContext of(String k1, String v1, String... rest) {
        MDC.put(k1, v1);
        for (int i = 0; i < rest.length; i += 2) {
            MDC.put(rest[i], rest[i + 1]);
        }
        return new LogContext();
    }

    private LogContext() {
    }

    @Override
    public void close() {
        MDC.clear();
    }

}
