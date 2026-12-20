package com.ppl.erp.vo;

public record MaterialEsSyncVO(
        String indexName,
        long syncedCount,
        long durationMs,
        boolean rebuilt
) {
}
