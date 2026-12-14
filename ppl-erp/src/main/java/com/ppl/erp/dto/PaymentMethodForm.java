package com.ppl.erp.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PaymentMethodForm(
        @NotBlank(message = "请输入描述")
        @Size(max = 120, message = "描述最多 120 个字符")
        String description,
        @NotNull(message = "请选择是否为信用证")
        Boolean letterOfCredit,
        @NotNull(message = "请输入付款周期")
        @PositiveOrZero(message = "付款周期不能小于 0")
        @Digits(integer = 10, fraction = 0, message = "付款周期须为整数")
        @Max(value = Integer.MAX_VALUE, message = "付款周期超出允许范围")
        BigDecimal paymentDays
) {
    public PaymentMethodForm {
        description = description == null ? null : description.strip();
    }
}
