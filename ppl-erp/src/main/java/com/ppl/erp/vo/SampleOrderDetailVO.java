package com.ppl.erp.vo;

import com.fasterxml.jackson.databind.JsonNode;

public record SampleOrderDetailVO(
        Long id,
        Integer version,
        Boolean merged,
        String mergedWithOperator,
        FormData form,
        JsonNode style,
        JsonNode bomItems,
        JsonNode images,
        JsonNode instructions
) {
    public SampleOrderDetailVO(
            Long id,
            FormData form,
            JsonNode style,
            JsonNode bomItems,
            JsonNode images,
            JsonNode instructions
    ) {
        this(id, 1, Boolean.FALSE, "", form, style, bomItems, images, instructions);
    }
    public record FormData(
            String sampleOrderNo,
            String groupName,
            String orderDate,
            String season,
            String code,
            String styleName,
            String customer,
            String agent,
            String factory,
            String sampleType,
            String deliveryDate,
            String merchandiser,
            String patternMaker,
            String currency,
            String exchangeRate,
            String patternFinishDate,
            String sampleFinishDate,
            String roundNo,
            String workSeconds,
            String gst,
            String laborPrice,
            String createdBy,
            String createdAt,
            String updatedBy,
            String updatedAt,
            String orderStatus,
            String statusDate,
            String statusRemark
    ) {
    }
}
