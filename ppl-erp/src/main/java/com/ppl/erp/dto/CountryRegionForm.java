package com.ppl.erp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CountryRegionForm(
        @NotBlank(message = "请输入代码")
        @Size(max = 32, message = "代码最多 32 个字符")
        String code,
        @NotBlank(message = "请输入名称")
        @Size(max = 120, message = "名称最多 120 个字符")
        String name,
        @Size(max = 64, message = "地区最多 64 个字符")
        String region,
        @Size(max = 32, message = "国家代码最多 32 个字符")
        String countryCode
) {
}
