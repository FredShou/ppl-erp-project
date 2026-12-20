package com.ppl.erp.vo;

import java.util.List;

public record MaterialTypeTreeResponse(
        List<MaterialTypeNode> records,
        long total,
        long level1Count,
        long level2Count,
        long level3Count
) {
}
