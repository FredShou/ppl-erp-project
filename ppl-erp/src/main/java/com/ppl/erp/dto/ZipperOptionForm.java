package com.ppl.erp.dto;

import com.ppl.erp.entity.ZipperOptionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ZipperOptionForm(
        @NotNull(message = "请选择类型")
        ZipperOptionType optionType,

        @NotBlank(message = "请输入名称")
        @Size(max = 100, message = "名称不能超过 100 个字符")
        String value,

        @Min(value = 0, message = "排序号不能小于 0")
        @Max(value = 999999, message = "排序号不能大于 999999")
        Integer sortOrder,

        @Size(max = 255, message = "备注不能超过 255 个字符")
        String remark
) {
}
