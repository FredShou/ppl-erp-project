package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("base_material")
public class Material {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long materialTypeId;
    private String code;
    private String description;
    private String edgeToEdgeWidth;
    private String cuttableWidth;
    private String composition;
    private String gramWeight;
    private String specification;
    private String zipperBrand;
    private String zipperMaterial;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long bomUnitId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long purchaseUnitId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long inventoryUnitId;
    private MaterialPlanningLevel planningLevel;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer deliveryDays;
    private Boolean oneTimeReceipt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal underReceiptPercent;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal overReceiptPercent;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String detailDescription;
    private String imageObjectKey;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String attributesJson;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String customersJson;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String suppliersJson;
    private Boolean disabled;
    private String updatedBy;
    private LocalDateTime updatedAt;
}
