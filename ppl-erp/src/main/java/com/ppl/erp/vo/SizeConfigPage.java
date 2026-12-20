package com.ppl.erp.vo;

import com.ppl.erp.entity.SizeConfig;

import java.util.List;

public record SizeConfigPage(List<SizeConfig> records, long total) {
}
