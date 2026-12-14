package com.ppl.erp.vo;

import com.ppl.erp.entity.Warehouse;

import java.util.List;

public record WarehousePage(List<Warehouse> records, long total) {
}
