package com.ppl.erp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record SeasonForm(
    @NotBlank(message = "请输入季节") @Size(max = 16, message = "季节最多 16 个字符")
    @Pattern(regexp = "[A-Z0-9][A-Z0-9 _-]*", message = "季节须为英文字母、数字、空格、下划线或连字符") String code,
    @NotNull(message = "请选择禁止状态") Boolean disabled
) {
    public SeasonForm { code = code == null ? null : code.strip().toUpperCase(Locale.ROOT); }
}
