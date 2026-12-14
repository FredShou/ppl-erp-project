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
@TableName("base_process_vocabulary")
public class ProcessVocabulary {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long standardTimeId;
    private String processType;
    private String processGroup;
    private String description;
    private String machineType;
    private String fabricLevel;
    private String processGrade;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal gstMinutes;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal tovValue;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal unitPrice;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
