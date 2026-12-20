package com.ppl.erp.dto;

import com.ppl.erp.entity.MaterialPlanningLevel;
import jakarta.validation.constraints.Size;

public record MaterialFilter(
        @Size(max = 120, message = "关键词不能超过 120 个字符")
        String keyword,
        @Size(max = 16, message = "大类编码不能超过 16 个字符")
        String majorCategory,
        Long materialTypeId,
        MaterialPlanningLevel planningLevel,
        Boolean disabled
) {
}
