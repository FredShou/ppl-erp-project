package com.ppl.erp.vo;

import com.ppl.erp.entity.ZipperOption;

import java.util.List;

public record ZipperOptionPage(List<ZipperOption> records, long total) {
}
