package com.ppl.erp.vo;

import com.ppl.erp.entity.MaterialPlanningLevel;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

public record MaterialDetailVO(
        Long id,
        Long materialTypeId,
        String materialTypeCode,
        String materialTypeName,
        String majorCategory,
        String code,
        String description,
        String edgeToEdgeWidth,
        String cuttableWidth,
        String composition,
        String gramWeight,
        String specification,
        String zipperBrand,
        String zipperMaterial,
        Long bomUnitId,
        String bomUnitCode,
        String bomUnitName,
        Long purchaseUnitId,
        String purchaseUnitCode,
        String purchaseUnitName,
        Long inventoryUnitId,
        String inventoryUnitCode,
        String inventoryUnitName,
        MaterialPlanningLevel planningLevel,
        Integer deliveryDays,
        Boolean oneTimeReceipt,
        BigDecimal underReceiptPercent,
        BigDecimal overReceiptPercent,
        String detailDescription,
        String imageObjectKey,
        String imageUrl,
        Map<String, String> attributes,
        Boolean disabled,
        String updatedBy,
        LocalDateTime updatedAt
) {
}
