package com.ppl.erp.vo;

import com.ppl.erp.entity.StyleProcessSheet;

import java.util.List;

public record StyleProcessSheetPage(List<StyleProcessSheet> records, long total) {
}
