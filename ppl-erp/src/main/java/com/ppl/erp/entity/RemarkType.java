package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("base_remark_type")
public class RemarkType {

    public static final String CATEGORY_PRDT_INST = "PRDT INST";
    public static final String CATEGORY_SYSTEM = "SYSTEM";

    @TableId(type = IdType.AUTO)
    private Long id;
    private String category;
    private String code;
    private String description;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
