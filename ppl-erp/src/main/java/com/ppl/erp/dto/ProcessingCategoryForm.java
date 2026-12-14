package com.ppl.erp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProcessingCategoryForm(
        @NotBlank(message = "请输入代码")
        @Size(max = 16, message = "代码最多 16 个字符")
        String code,
        @NotBlank(message = "请输入描述")
        @Size(max = 120, message = "描述最多 120 个字符")
        String description,
        @NotNull(message = "请选择是否系统定义")
        Boolean systemDefined,
        @NotNull(message = "请选择是否特殊工艺")
        Boolean specialProcess
) {
    public ProcessingCategoryForm {
        code = code == null ? null : code.strip();
        description = description == null ? null : description.strip();
    }
}
