package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("base_action_code")
public class ActionCode {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String category;
    private String actionGroup;
    private Integer sourceSequence;
    private String description;
    private String shortName;
    private String code;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal tmu;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal minutes;
    private String motionElements;
    private String applicationScope;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
