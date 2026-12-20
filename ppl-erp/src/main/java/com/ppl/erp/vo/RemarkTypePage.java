package com.ppl.erp.vo;

import com.ppl.erp.entity.RemarkType;

import java.util.List;

public record RemarkTypePage(List<RemarkType> records, long total) {
}
