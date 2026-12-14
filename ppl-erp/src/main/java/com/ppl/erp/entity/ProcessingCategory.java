package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("base_processing_category")
public class ProcessingCategory {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String description;
    private Boolean systemDefined;
    private Boolean specialProcess;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
