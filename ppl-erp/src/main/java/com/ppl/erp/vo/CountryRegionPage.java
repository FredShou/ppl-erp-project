package com.ppl.erp.vo;

import com.ppl.erp.entity.CountryRegion;

import java.util.List;

public record CountryRegionPage(List<CountryRegion> records, long total) {
}
