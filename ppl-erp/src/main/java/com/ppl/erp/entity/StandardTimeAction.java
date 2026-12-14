package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("base_standard_time_action")
public class StandardTimeAction {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long standardTimeId;
    private Integer lineNo;
    private Integer sourceSequence;
    private String actionCode;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal frequency;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal machineTime;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal manualTime;
    private LocalDateTime updatedAt;
}
