package com.ppl.erp.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ActionCodeForm(
        @NotBlank(message = "请输入动作分类") @Size(max = 120, message = "动作分类最多 120 个字符") String category,
        @Size(max = 120, message = "动作分组最多 120 个字符") String actionGroup,
        Integer sourceSequence,
        @Size(max = 500, message = "动作描述最多 500 个字符") String description,
        @Size(max = 120, message = "中文缩写最多 120 个字符") String shortName,
        @NotBlank(message = "请输入动作代码") @Size(max = 32, message = "动作代码最多 32 个字符") String code,
        @PositiveOrZero(message = "TMU 不能小于 0") @Digits(integer = 8, fraction = 2, message = "TMU 最多 8 位整数和 2 位小数") BigDecimal tmu,
        @PositiveOrZero(message = "分钟数不能小于 0") @Digits(integer = 8, fraction = 2, message = "分钟数最多 8 位整数和 2 位小数") BigDecimal minutes,
        @Size(max = 500, message = "动素最多 500 个字符") String motionElements,
        @Size(max = 1000, message = "应用范围最多 1000 个字符") String applicationScope
) {
    public ActionCodeForm {
        category = clean(category);
        actionGroup = clean(actionGroup);
        description = clean(description);
        shortName = clean(shortName);
        code = clean(code).toUpperCase();
        motionElements = clean(motionElements);
        applicationScope = clean(applicationScope);
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }
}
