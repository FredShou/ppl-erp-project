package com.ppl.erp.vo;

import com.ppl.erp.entity.ProcessingCategory;

import java.util.List;

public record ProcessingCategoryPage(List<ProcessingCategory> records, long total) {
}
