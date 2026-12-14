package com.ppl.erp.dto;

import jakarta.validation.constraints.Size;

public record StandardTimeConfigFilter(
        @Size(max = 120) String keyword,
        @Size(max = 120) String sourceFileName,
        @Size(max = 120) String sheetName,
        Boolean disabled
) {
}
