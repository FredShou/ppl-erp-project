package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("style_process_sheet")
public class StyleProcessSheet {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNumber;
    private String styleDescription;
    private String customer;
    private String styleNumber;
    private LocalDateTime analysisDate;
    private String analyst;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal gstMinutes;
    private String imageUrl;
    private Integer processNo;
    private String videoCode;
    private String processDescription;
    private String machineType;
    private String fabricType;
    private String processGrade;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal basicTime;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal gstTimeMinutes;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal videoTimeMinutes;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal speedFactor;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private BigDecimal finalTime;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
