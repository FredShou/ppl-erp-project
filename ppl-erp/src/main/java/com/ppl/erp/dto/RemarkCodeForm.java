package com.ppl.erp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RemarkCodeForm(
        @NotNull(message = "请选择备注类型")
        Long remarkTypeId,
        @NotBlank(message = "请输入代码")
        @Size(max = 32, message = "代码最多 32 个字符")
        String code,
        @NotBlank(message = "请输入备注")
        @Size(max = 2000, message = "备注最多 2000 个字符")
        String content
) {
    public RemarkCodeForm {
        code = code == null ? null : code.strip();
        content = content == null ? null : content.strip();
    }
}
