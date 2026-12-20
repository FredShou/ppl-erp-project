package com.ppl.erp.dto;

import com.ppl.erp.entity.MaterialPlanningLevel;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Map;

public record MaterialForm(
        @NotNull(message = "请选择物料种类")
        Long materialTypeId,

        @Pattern(regexp = "^$|^[A-Za-z0-9._/-]{1,64}$", message = "物料编号须为 1 至 64 个字母、数字或 . _ / - 字符")
        String code,

        @Size(max = 255, message = "描述不能超过 255 个字符")
        String description,

        @Size(max = 100, message = "边到边门幅不能超过 100 个字符")
        String edgeToEdgeWidth,

        @Size(max = 100, message = "可裁门幅不能超过 100 个字符")
        String cuttableWidth,

        @Size(max = 255, message = "成份不能超过 255 个字符")
        String composition,

        @Size(max = 100, message = "克重不能超过 100 个字符")
        String gramWeight,

        @Size(max = 255, message = "规格不能超过 255 个字符")
        String specification,

        @Size(max = 100, message = "品牌不能超过 100 个字符")
        String zipperBrand,

        @Size(max = 100, message = "材质不能超过 100 个字符")
        String zipperMaterial,

        Long bomUnitId,
        Long purchaseUnitId,
        Long inventoryUnitId,

        @NotNull(message = "请选择计划等级")
        MaterialPlanningLevel planningLevel,

        @Min(value = 0, message = "交货天数不能小于 0")
        @Max(value = 9999, message = "交货天数不能大于 9999")
        Integer deliveryDays,

        Boolean oneTimeReceipt,

        @DecimalMin(value = "0", message = "少收百分比不能小于 0")
        @DecimalMax(value = "100", message = "少收百分比不能大于 100")
        BigDecimal underReceiptPercent,

        @DecimalMin(value = "0", message = "超收百分比不能小于 0")
        @DecimalMax(value = "100", message = "超收百分比不能大于 100")
        BigDecimal overReceiptPercent,

        @Size(max = 4000, message = "详述不能超过 4000 个字符")
        String detailDescription,

        @Size(max = 512, message = "图片路径过长")
        String imageObjectKey,

        Map<String, String> attributes
) {
}
