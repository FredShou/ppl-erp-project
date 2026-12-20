package com.ppl.erp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

public record MaterialTypeForm(
        Long parentId,
        Integer sortOrder,
        @NotBlank(message = "请输入代码")
        @Pattern(regexp = "[A-Z0-9_-]{1,32}", message = "代码须为 1 至 32 个英文字母、数字、短横线或下划线")
        String code,
        @Pattern(regexp = "^$|^[A-Z0-9_-]{1,32}$", message = "物料编号开头须为 1 至 32 个英文字母、数字、短横线或下划线")
        String codePrefix,
        @NotBlank(message = "请输入名称")
        @Size(max = 120, message = "名称最多 120 个字符")
        String name,
        @Size(max = 120, message = "英文/简称最多 120 个字符")
        String name2,
        @NotBlank(message = "请选择大类")
        @Pattern(regexp = "01|02", message = "大类仅支持面料(01)或辅料(02)")
        String majorCategory,
        Boolean disabled
) {
    public MaterialTypeForm {
        code = code == null ? null : code.strip();
        if (code != null && code.matches("[A-Za-z0-9_-]{1,32}")) {
            code = code.toUpperCase(Locale.ROOT);
        }
        codePrefix = normalize(codePrefix);
        if (!codePrefix.isEmpty() && codePrefix.matches("[A-Za-z0-9_-]{1,32}")) {
            codePrefix = codePrefix.toUpperCase(Locale.ROOT);
        }
        name = name == null ? null : name.strip();
        name2 = normalize(name2);
        majorCategory = normalize(majorCategory).toUpperCase(Locale.ROOT);
        if (disabled == null) {
            disabled = false;
        }
    }

    private static String normalize(String value) {
        return value == null ? "" : value.strip();
    }
}
