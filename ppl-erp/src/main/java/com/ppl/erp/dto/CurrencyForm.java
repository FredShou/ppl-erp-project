package com.ppl.erp.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

public record CurrencyForm(
        @NotBlank(message = "请输入代码")
        @Pattern(regexp = "[A-Z]{3}", message = "代码须为 3 个英文字母")
        String code,
        @NotBlank(message = "请输入名称")
        @Size(max = 120, message = "名称最多 120 个字符")
        String name,
        @NotNull(message = "请选择是否有辅币")
        Boolean hasCent,
        @NotNull(message = "请输入汇率")
        @Positive(message = "汇率须大于 0")
        @Digits(integer = 12, fraction = 6, message = "汇率最多 12 位整数和 6 位小数")
        BigDecimal exchangeRate,
        @NotNull(message = "请选择兑换日期")
        LocalDate exchangeDate
) {
    public CurrencyForm {
        code = code == null ? null : code.strip().toUpperCase(Locale.ROOT);
        name = name == null ? null : name.strip();
    }
}
