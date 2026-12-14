package com.ppl.erp.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProcessVocabularyForm(
        @NotNull(message = "请从工序大类中选择工序")
        @Positive
        Long standardTimeId,
        @NotBlank(message = "请选择工序页签")
        @Size(max = 120, message = "工序页签最多 120 个字符")
        String processType,
        @NotBlank(message = "请输入部位")
        @Size(max = 120, message = "部位最多 120 个字符")
        String processGroup,
        @NotBlank(message = "请输入机器类型")
        @Size(max = 120, message = "机器类型最多 120 个字符")
        String machineType,
        @NotBlank(message = "请输入面料等级")
        @Size(max = 16, message = "面料等级最多 16 个字符")
        String fabricLevel,
        @NotBlank(message = "请输入工序等级")
        @Size(max = 16, message = "工序等级最多 16 个字符")
        String processGrade,
        @NotNull(message = "请输入 GST 时间")
        @PositiveOrZero(message = "GST 时间不能小于 0")
        @Digits(integer = 8, fraction = 2, message = "GST 时间最多 8 位整数和 2 位小数")
        BigDecimal gstMinutes,
        @PositiveOrZero(message = "TOV 值不能小于 0")
        @Digits(integer = 8, fraction = 2, message = "TOV 值最多 8 位整数和 2 位小数")
        BigDecimal tovValue,
        @PositiveOrZero(message = "单价不能小于 0")
        @Digits(integer = 8, fraction = 2, message = "单价最多 8 位整数和 2 位小数")
        BigDecimal unitPrice
) {
    public ProcessVocabularyForm {
        processType = clean(processType);
        processGroup = clean(processGroup);
        machineType = clean(machineType);
        fabricLevel = clean(fabricLevel);
        processGrade = clean(processGrade);
    }

    private static String clean(String value) {
        return value == null ? null : value.strip();
    }
}
