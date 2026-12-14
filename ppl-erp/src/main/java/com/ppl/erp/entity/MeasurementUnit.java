package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("base_measurement_unit")
public class MeasurementUnit {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String name;
    private MeasurementUnitType unitType;
    private Boolean baseUnit;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal ratio;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long minorUnitId;
    @TableField(exist = false)
    private String minorUnitCode;
    private Boolean displayFormat;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
