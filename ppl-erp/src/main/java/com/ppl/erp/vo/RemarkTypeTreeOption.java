package com.ppl.erp.vo;

public record RemarkTypeTreeOption(
        long id,
        String category,
        String code,
        String description,
        boolean disabled,
        long codeCount
) {
}
