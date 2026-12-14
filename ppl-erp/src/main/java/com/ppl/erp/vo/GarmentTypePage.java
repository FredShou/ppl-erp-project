package com.ppl.erp.vo;

import com.ppl.erp.entity.GarmentType;

import java.util.List;

public record GarmentTypePage(List<GarmentType> records, long total) {
}
