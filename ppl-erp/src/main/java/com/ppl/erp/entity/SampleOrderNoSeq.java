package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sample_order_no_seq")
public class SampleOrderNoSeq {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private LocalDateTime createdAt;
}
