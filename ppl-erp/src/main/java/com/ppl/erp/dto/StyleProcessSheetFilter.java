package com.ppl.erp.dto;

import jakarta.validation.constraints.Size;

public record StyleProcessSheetFilter(
        @Size(max = 120) String keyword,
        @Size(max = 120) String orderNumber,
        @Size(max = 120) String styleNumber,
        Boolean disabled
) {
}
