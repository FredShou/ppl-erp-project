package com.ppl.erp.vo;

import java.time.Instant;

public record MaterialImageVO(
        String objectKey,
        String url,
        String filename,
        String contentType,
        long size,
        Instant uploadedAt
) {
}
