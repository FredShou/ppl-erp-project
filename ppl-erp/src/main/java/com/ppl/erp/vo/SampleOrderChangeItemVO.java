package com.ppl.erp.vo;

public record SampleOrderChangeItemVO(
        String section,
        String field,
        String changeType,
        String oldValue,
        String newValue
) {
}
