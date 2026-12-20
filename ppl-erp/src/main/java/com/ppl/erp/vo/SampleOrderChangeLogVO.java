package com.ppl.erp.vo;

import java.util.List;

public record SampleOrderChangeLogVO(
        Long id,
        Long sampleOrderId,
        String sampleOrderNo,
        String action,
        String actionLabel,
        String summary,
        List<SampleOrderChangeItemVO> changes,
        String operator,
        String createdAt
) {
}
