package com.ppl.erp.vo;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;

public record SampleOrderCurrencyOption(
        long id,
        String code,
        String name,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        BigDecimal exchangeRate
) {
}
