package com.ppl.erp.vo;

import com.ppl.erp.entity.ExpenseType;

import java.util.List;

public record ExpenseTypePage(List<ExpenseType> records, long total) {
}
