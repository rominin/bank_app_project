package ru.practicum.java.frontui.service;

import io.micrometer.observation.annotation.Observed;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.practicum.java.frontui.client.ExchangeClient;
import ru.practicum.java.frontui.dto.ExchangeRateResponseDto;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ExchangeService {

    private final ExchangeClient exchangeClient;

    @Observed(name = "ui.exchange.get-rates", contextualName = "get-rates",
            lowCardinalityKeyValues = {"component", "front-ui"})
    public List<ExchangeRateResponseDto> getRates(String base) {
        return exchangeClient.getRates(base);
    }

}
