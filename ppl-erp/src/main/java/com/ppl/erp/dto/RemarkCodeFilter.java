package com.ppl.erp.dto;

import jakarta.validation.constraints.Size;

public record RemarkCodeFilter(
        Long remarkTypeId,
        @Size(max = 120) String keyword
) {
}
