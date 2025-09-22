package ru.practicum.java.exchangeservice.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import ru.practicum.java.exchangeservice.dto.CurrencyRateDto;

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.Mockito.*;

class ExchangeRatesListenerUnitTest {

    @Test
    void onExchangeRate_delegatesToService() {
        ExchangeService exchangeService = mock(ExchangeService.class);
        ExchangeRatesListener listener = new ExchangeRatesListener(exchangeService);

        var dto = CurrencyRateDto.builder()
                .from("USD").to("RUB").rate(new BigDecimal("90.00")).timestamp(Instant.now())
                .build();

        listener.onExchangeRate(dto);

        verify(exchangeService).save(ArgumentMatchers.eq(dto));
    }
}
