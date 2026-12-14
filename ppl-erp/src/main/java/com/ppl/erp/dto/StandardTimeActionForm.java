package com.ppl.erp.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record StandardTimeActionForm(
        Integer sourceSequence,
        @NotBlank(message = "请输入动作代码") @Size(max = 32, message = "动作代码最多 32 个字符") String actionCode,
        @PositiveOrZero(message = "频率不能小于 0") @Digits(integer = 8, fraction = 2, message = "频率最多 8 位整数和 2 位小数") BigDecimal frequency,
        @PositiveOrZero(message = "机器时间不能小于 0") @Digits(integer = 8, fraction = 2, message = "机器时间最多 8 位整数和 2 位小数") BigDecimal machineTime,
        @PositiveOrZero(message = "手工时间不能小于 0") @Digits(integer = 8, fraction = 2, message = "手工时间最多 8 位整数和 2 位小数") BigDecimal manualTime
) {
    public StandardTimeActionForm {
        actionCode = actionCode == null ? "" : actionCode.strip().toUpperCase();
    }
}
