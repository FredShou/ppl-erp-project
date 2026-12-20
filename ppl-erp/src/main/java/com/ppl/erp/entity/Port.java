package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("base_port")
public class Port {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String name;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
