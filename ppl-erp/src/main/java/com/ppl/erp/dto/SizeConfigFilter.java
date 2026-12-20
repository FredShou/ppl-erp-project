package com.ppl.erp.dto;

import jakarta.validation.constraints.Size;

public record SizeConfigFilter(
        @Size(max = 120) String keyword,
        @Size(max = 32) String groupCode,
        Boolean disabled
) {
}
