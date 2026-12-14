package com.ppl.erp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ExpenseTypeForm(
        @NotBlank(message = "请输入类型")
        @Size(max = 16, message = "类型最多 16 个字符")
        String code,
        @NotBlank(message = "请输入描述")
        @Size(max = 120, message = "描述最多 120 个字符")
        String description,
        @Size(max = 120, message = "账目最多 120 个字符")
        String account
) {
    public ExpenseTypeForm {
        code = code == null ? null : code.strip();
        description = description == null ? null : description.strip();
        account = account == null ? "" : account.strip();
    }
}
