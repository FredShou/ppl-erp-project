package com.ppl.erp.vo;

public record MaterialEsStatusVO(
        boolean enabled,
        boolean connected,
        String indexName,
        boolean indexExists,
        long documentCount,
        boolean ikAvailable,
        String message
) {
}
