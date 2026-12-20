package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sample_order_change_log")
public class SampleOrderChangeLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sampleOrderId;
    private String sampleOrderNo;
    private String action;
    private String actionLabel;
    private String summary;
    private String changesJson;
    private String operator;
    private LocalDateTime createdAt;
}
