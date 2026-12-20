package com.ppl.erp.vo;

import com.ppl.erp.entity.MaterialUsage;

import java.util.List;

public record MaterialUsagePage(List<MaterialUsage> records, long total) {
}
