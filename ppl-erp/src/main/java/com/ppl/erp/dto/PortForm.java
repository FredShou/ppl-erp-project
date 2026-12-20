package com.ppl.erp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PortForm(
        @NotBlank(message = "请输入代码")
        @Size(max = 32, message = "代码最多 32 个字符")
        String code,
        @Size(max = 120, message = "名称最多 120 个字符")
        String name
) {
    public PortForm {
        code = code == null ? null : code.strip();
        name = name == null ? "" : name.strip();
    }
}
