package ru.practicum.java.frontui.service;

import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.practicum.java.frontui.client.CashClient;
import ru.practicum.java.frontui.dto.OperationRequestDto;

@Service
@RequiredArgsConstructor
public class CashService {

    private final CashClient cashClient;

    @Observed(name = "ui.cash.process", contextualName = "process-cash",
            lowCardinalityKeyValues = {"component", "front-ui"})
    public void processOperation(OperationRequestDto operation) {
        cashClient.process(operation);
    }

}
