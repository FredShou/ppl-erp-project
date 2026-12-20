package com.ppl.erp.vo;

import com.ppl.erp.entity.RemarkCode;

import java.util.List;

public record RemarkCodePage(List<RemarkCode> records, long total) {
}
