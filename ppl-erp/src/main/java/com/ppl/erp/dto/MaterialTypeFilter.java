package com.ppl.erp.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record MaterialTypeFilter(
        @Size(max = 120) String keyword,
        @Min(1) @Max(3) Integer level,
        @Size(max = 16) String majorCategory,
        Boolean disabled
) {
}
