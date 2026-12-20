package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("base_remark_code")
public class RemarkCode {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long remarkTypeId;
    private String code;
    private String content;
    private LocalDateTime updatedAt;
}
