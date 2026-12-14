package com.ppl.erp.vo;

import com.ppl.erp.entity.Currency;

import java.util.List;

public record CurrencyPage(List<Currency> records, long total) {
}
