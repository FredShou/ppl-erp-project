package com.ppl.erp.vo;

public record SampleOrderSummaryVO(
        Long id,
        String sampleOrderNo,
        String groupName,
        String orderDate,
        String season,
        String styleNo,
        String styleName,
        String customer,
        String factory,
        String sampleType,
        String deliveryDate,
        String merchandiser,
        String orderStatus,
        String imageUrl,
        String createdBy,
        String createdAt,
        String updatedBy,
        String updatedAt
) {
}
