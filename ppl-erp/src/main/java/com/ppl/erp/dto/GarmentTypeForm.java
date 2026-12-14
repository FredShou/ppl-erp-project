package com.ppl.erp.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Locale;

public record GarmentTypeForm(
        @NotBlank(message = "请输入代码")
        @Pattern(regexp = "[A-Z0-9]{1,16}", message = "代码须为 1 至 16 个英文字母或数字")
        String code,
        @NotBlank(message = "请输入描述")
        @Size(max = 120, message = "描述最多 120 个字符")
        String description,
        @NotNull(message = "请输入默认SMV")
        @PositiveOrZero(message = "默认SMV不能小于 0")
        @Digits(integer = 10, fraction = 6, message = "默认SMV最多 10 位整数和 6 位小数")
        BigDecimal defaultSmv,
        @NotNull(message = "请选择禁止状态")
        Boolean disabled
) {
    public GarmentTypeForm {
        code = code == null ? null : code.strip();
        if (code != null && code.matches("[A-Za-z0-9]{1,16}")) {
            code = code.toUpperCase(Locale.ROOT);
        }
        description = description == null ? null : description.strip();
    }
}
