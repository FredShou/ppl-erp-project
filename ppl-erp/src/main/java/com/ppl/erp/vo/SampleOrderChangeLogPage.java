package com.ppl.erp.vo;

import java.util.List;

public record SampleOrderChangeLogPage(
        List<SampleOrderChangeLogVO> records,
        long total
) {
}
