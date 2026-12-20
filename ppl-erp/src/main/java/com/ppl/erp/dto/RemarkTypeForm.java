package com.ppl.erp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RemarkTypeForm(
        @NotBlank(message = "请选择类型")
        @Pattern(regexp = "PRDT INST|SYSTEM", message = "类型须为 PRDT INST 或 SYSTEM")
        String category,
        @NotBlank(message = "请输入代码")
        @Size(max = 32, message = "代码最多 32 个字符")
        String code,
        @NotBlank(message = "请输入描述")
        @Size(max = 120, message = "描述最多 120 个字符")
        String description
) {
    public RemarkTypeForm {
        category = category == null ? null : category.strip();
        code = code == null ? null : code.strip();
        description = description == null ? null : description.strip();
    }
}
