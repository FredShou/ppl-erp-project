package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("base_garment_type")
public class GarmentType {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String description;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal defaultSmv;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
