package com.ppl.erp.vo;

import java.util.List;

public record SampleOrderPage(List<SampleOrderSummaryVO> records, long total) {
}
