package com.ppl.erp.dto;

import jakarta.validation.constraints.Size;

public record ActionCodeFilter(
        @Size(max = 120) String keyword,
        @Size(max = 120) String category,
        Boolean disabled
) {
}
