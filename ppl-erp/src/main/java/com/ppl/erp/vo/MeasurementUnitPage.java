package com.ppl.erp.vo;

import com.ppl.erp.entity.MeasurementUnit;

import java.util.List;

public record MeasurementUnitPage(List<MeasurementUnit> records, long total) {
}
