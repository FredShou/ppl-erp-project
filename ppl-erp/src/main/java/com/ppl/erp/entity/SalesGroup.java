package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("base_sales_group")
public class SalesGroup {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String description;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
