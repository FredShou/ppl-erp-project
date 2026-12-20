package com.ppl.erp.vo;

import com.ppl.erp.entity.SalesGroup;

import java.util.List;

public record SalesGroupPage(List<SalesGroup> records, long total) {
}
