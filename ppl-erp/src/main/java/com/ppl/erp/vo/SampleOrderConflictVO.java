package com.ppl.erp.vo;

import java.util.List;

public record SampleOrderConflictVO(
        SampleOrderDetailVO latest,
        SampleOrderDetailVO mergedDraft,
        List<SampleOrderConflictItemVO> conflicts
) {
}
