package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("base_size")
public class SizeConfig {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String groupCode;
    private String code;
    private Integer seqNo;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
