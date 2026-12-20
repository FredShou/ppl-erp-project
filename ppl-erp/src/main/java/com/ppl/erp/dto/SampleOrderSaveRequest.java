package com.ppl.erp.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record SampleOrderSaveRequest(
        @NotNull(message = "样板单主表不能为空")
        @Valid
        FormData form,
        JsonNode style,
        JsonNode bomItems,
        JsonNode images,
        JsonNode instructions,
        Boolean draft,
        Integer baseVersion,
        BaseSnapshot base
) {
    public SampleOrderSaveRequest(
            FormData form,
            JsonNode style,
            JsonNode bomItems,
            JsonNode images,
            JsonNode instructions
    ) {
        this(form, style, bomItems, images, instructions, Boolean.FALSE, null, null);
    }

    public SampleOrderSaveRequest(
            FormData form,
            JsonNode style,
            JsonNode bomItems,
            JsonNode images,
            JsonNode instructions,
            Boolean draft
    ) {
        this(form, style, bomItems, images, instructions, draft, null, null);
    }

    public boolean isDraft() {
        return Boolean.TRUE.equals(draft);
    }

    public record BaseSnapshot(
            FormData form,
            JsonNode style,
            JsonNode bomItems,
            JsonNode images,
            JsonNode instructions
    ) {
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
            String orderStatus,
            String statusDate,
            String statusRemark
    ) {
    }
}
