package com.ppl.erp.dto;

import jakarta.validation.constraints.Size;

public record CountryRegionFilter(
        @Size(max = 120) String keyword,
        @Size(max = 64) String region,
        Boolean disabled
) {
}
