package com.ppl.erp.dto;

import jakarta.validation.constraints.Size;

public record ProcessVocabularyFilter(
        @Size(max = 120) String keyword,
        @Size(max = 120) String processType,
        @Size(max = 120) String sourcePage,
        @Size(max = 120) String processGroup,
        @Size(max = 120) String machineType,
        Boolean disabled
) {
}
