package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("base_standard_time")
public class StandardTimeConfig {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String sourceFileName;
    private String sheetName;
    private Integer variantNo;
    private String processName;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal machineTimeTotal;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal manualTimeTotal;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal totalTmu;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal weightedTmu;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal standardMinutes;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
