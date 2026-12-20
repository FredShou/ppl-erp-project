package com.ppl.erp.vo;

import com.ppl.erp.entity.SampleType;

import java.util.List;

public record SampleTypePage(List<SampleType> records, long total) {
}
