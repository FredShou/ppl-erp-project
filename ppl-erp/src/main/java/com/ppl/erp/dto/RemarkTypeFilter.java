package com.ppl.erp.dto;

import jakarta.validation.constraints.Size;

public record RemarkTypeFilter(
        @Size(max = 120) String keyword,
        @Size(max = 32) String category,
        Boolean disabled
) {
}
