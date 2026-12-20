package com.ppl.erp.vo;

public record SampleOrderConflictItemVO(
        String conflictId,
        String section,
        String field,
        String path,
        String baseValue,
        String serverValue,
        String localValue,
        String serverUpdatedBy,
        String serverUpdatedAt
) {
}
