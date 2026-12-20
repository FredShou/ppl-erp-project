package com.ppl.erp.dto;

import jakarta.validation.constraints.Size;

public record SampleTypeFilter(
        @Size(max = 120) String keyword,
        Boolean disabled
) {
}
