package com.ppl.erp.vo;

import java.time.Instant;

public record SampleOrderImageVO(
        String objectKey,
        String url,
        String originalFilename,
        String contentType,
        long size,
        Instant lastModified
) {
}
