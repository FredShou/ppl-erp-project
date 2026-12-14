package com.ppl.erp.dto;

import com.ppl.erp.entity.MeasurementUnitType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Locale;

public record MeasurementUnitForm(
        @NotBlank(message = "请输入代码")
        @Pattern(regexp = "[A-Z0-9]{1,16}", message = "代码须为 1 至 16 个英文字母或数字")
        String code,
        @NotBlank(message = "请输入名称")
        @Size(max = 120, message = "名称最多 120 个字符")
        String name,
        @NotNull(message = "请选择单位类型")
        MeasurementUnitType unitType,
        @NotNull(message = "请选择是否为基本单位")
        Boolean baseUnit,
        @NotNull(message = "请输入比率")
        @Positive(message = "比率须大于 0")
        @Digits(integer = 12, fraction = 6, message = "比率最多 12 位整数和 6 位小数")
        BigDecimal ratio,
        @Positive(message = "小数单位无效")
        Long minorUnitId,
        @NotNull(message = "请选择显示格式")
        Boolean displayFormat
) {
    public MeasurementUnitForm {
        code = code == null ? null : code.strip().toUpperCase(Locale.ROOT);
        name = name == null ? null : name.strip();
    }
}
