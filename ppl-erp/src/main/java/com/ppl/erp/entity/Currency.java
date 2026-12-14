package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("base_currency")
public class Currency {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String name;
    private Boolean hasCent;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal exchangeRate;
    private LocalDate exchangeDate;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
