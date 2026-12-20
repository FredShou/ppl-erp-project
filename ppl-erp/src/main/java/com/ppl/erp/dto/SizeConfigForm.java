package com.ppl.erp.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SizeConfigForm(
        @NotBlank(message = "请输入组合")
        @Size(max = 32, message = "组合最多 32 个字符")
        String groupCode,
        @NotBlank(message = "请输入尺码")
        @Size(max = 32, message = "尺码最多 32 个字符")
        String code,
        @NotNull(message = "请输入序列号")
        @Min(value = 0, message = "序列号不能小于 0")
        @Max(value = 999999, message = "序列号不能大于 999999")
        Integer seqNo
) {
    public SizeConfigForm {
        groupCode = groupCode == null ? null : groupCode.strip();
        code = code == null ? null : code.strip();
    }
}
