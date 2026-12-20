package com.ppl.erp.vo;

import com.ppl.erp.entity.MaterialPlanningLevel;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MaterialItemVO(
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
        String imageUrl,
        Boolean disabled,
        String updatedBy,
        LocalDateTime updatedAt
) {
}
