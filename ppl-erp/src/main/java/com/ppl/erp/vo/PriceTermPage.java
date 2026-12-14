package com.ppl.erp.vo;

import com.ppl.erp.entity.PriceTerm;

import java.util.List;

public record PriceTermPage(List<PriceTerm> records, long total) {
}
