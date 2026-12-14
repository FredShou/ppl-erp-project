package com.ppl.erp.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record StandardTimeConfigForm(
        @NotBlank(message = "请输入来源文件名") @Size(max = 120, message = "来源文件名最多 120 个字符") String sourceFileName,
        @NotBlank(message = "请输入 Sheet 名称") @Size(max = 120, message = "Sheet 名称最多 120 个字符") String sheetName,
        @NotNull(message = "请输入工序版本号") @Positive(message = "工序版本号必须大于 0") Integer variantNo,
        @NotBlank(message = "请输入工序标准工时名称") @Size(max = 500, message = "工序标准工时名称最多 500 个字符") String processName,
        @NotNull(message = "请维护动作明细") @Size(max = 1000, message = "动作明细不能超过 1000 行") List<@Valid StandardTimeActionForm> actions
) {
    public StandardTimeConfigForm {
        sourceFileName = clean(sourceFileName);
        sheetName = clean(sheetName);
        processName = clean(processName);
        actions = actions == null ? List.of() : List.copyOf(actions);
    }

    private static String clean(String value) { return value == null ? "" : value.strip(); }
}
