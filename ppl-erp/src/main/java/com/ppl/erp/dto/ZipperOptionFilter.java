package com.ppl.erp.dto;

import com.ppl.erp.entity.ZipperOptionType;
import jakarta.validation.constraints.Size;

public record ZipperOptionFilter(
        @Size(max = 120, message = "关键词不能超过 120 个字符")
        String keyword,
        ZipperOptionType optionType,
        Boolean disabled
) {
}
