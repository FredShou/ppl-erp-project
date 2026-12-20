package com.ppl.erp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("base_zipper_option")
public class ZipperOption {

    @TableId(type = IdType.AUTO)
    private Long id;
    private ZipperOptionType optionType;
    private String value;
    private Integer sortOrder;
    private String remark;
    private Boolean disabled;
    private LocalDateTime updatedAt;
}
