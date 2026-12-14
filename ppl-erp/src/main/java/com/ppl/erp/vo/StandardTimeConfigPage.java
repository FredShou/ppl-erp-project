package com.ppl.erp.vo;

import com.ppl.erp.entity.StandardTimeConfig;

import java.util.List;

public record StandardTimeConfigPage(List<StandardTimeConfig> records, long total) {
}
