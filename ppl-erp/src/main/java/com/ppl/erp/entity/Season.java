package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("base_season")
public class Season {
    @TableId(type = IdType.AUTO) private Long id;
    private String code;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
