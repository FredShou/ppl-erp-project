package com.ppl.erp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MaterialUsageForm(
        @NotBlank(message = "请输入用途")
        @Size(max = 64, message = "用途最多 64 个字符")
        String name
) {
    public MaterialUsageForm {
        name = name == null ? null : name.strip();
    }
}
